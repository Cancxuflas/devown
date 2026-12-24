package com.devown.project;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.opportunity.model.Opportunity;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.organization.OrganizationAccess;
import com.devown.organization.model.Permission;
import com.devown.plan.PlanService;
import com.devown.project.ProjectAccess.Grant;
import com.devown.project.dto.ProjectDtos.AddMemberRequest;
import com.devown.project.dto.ProjectDtos.CreateProjectRequest;
import com.devown.project.dto.ProjectDtos.MemberInfoDto;
import com.devown.project.dto.ProjectDtos.ProjectDto;
import com.devown.project.dto.ProjectDtos.ProjectSummaryDto;
import com.devown.project.dto.ProjectDtos.UpdateMemberRequest;
import com.devown.project.dto.ProjectDtos.UpdateProjectRequest;
import com.devown.project.event.TeamChangedEvent;
import com.devown.project.model.DeliverableState;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectMember;
import com.devown.project.model.ProjectPermission;
import com.devown.project.model.ProjectRole;
import com.devown.project.model.ProjectStatus;
import com.devown.project.model.Task;
import com.devown.project.model.TaskState;
import com.devown.user.ContactChecker;
import com.devown.user.UserDirectory;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final DeliverableRepository deliverables;
    private final ProjectAccess access;
    private final AgreementService agreements;
    private final OrganizationAccess organizationAccess;
    private final PlanService plans;
    private final UserService users;
    private final ContactChecker contacts;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final MongoTemplate mongo;

    // ---------------------------------------------------------------- proyectos

    public ProjectDto create(String me, CreateProjectRequest req) {
        String orgId = req.organizationId() == null || req.organizationId().isBlank() ? null : req.organizationId();
        if (orgId != null) {
            organizationAccess.require(orgId, me, Permission.PROJECTS_MANAGE);
        }
        plans.requireRoomForProject(me, orgId);
        Project p = newProject(me, orgId, req.name(), req.description(), req.dueDate());
        p = projects.save(p);
        audit.project(p.getId(), me, "PROJECT_CREATED", "Proyecto creado");
        events.publishEvent(new TeamChangedEvent(p));
        return get(me, p.getId());
    }

    /**
     * Incorpora a una persona aceptada en una oportunidad. El primer colaborador crea el proyecto.
     *
     * @param alreadyAccepted la persona ya aceptó las condiciones (venían en la invitación)
     */
    public void joinFromOpportunity(Opportunity o, String userId, String proposedBy, String title,
                                    long amountCents, String terms, boolean alreadyAccepted) {
        Project project = projects.findByOpportunityId(o.getId()).orElseGet(() -> {
            Project p = newProject(o.getPublisherId(), o.getOrganizationId(), o.getTitle(), o.getDescription(), o.getDueDate());
            p.setOpportunityId(o.getId());
            try {
                p = projects.save(p);
            } catch (DuplicateKeyException e) {
                return projects.findByOpportunityId(o.getId()).orElseThrow(() -> e);
            }
            audit.project(p.getId(), o.getPublisherId(), "PROJECT_CREATED", "Proyecto creado a partir de la oportunidad");
            return p;
        });
        mongo.updateFirst(Query.query(Criteria.where("_id").is(o.getId())),
                new Update().set("projectId", project.getId()), Opportunity.class);
        ProjectAccess.requireOpen(project);
        addMember(project.getId(), userId, proposedBy, title, amountCents, terms);
        if (alreadyAccepted) {
            agreements.acceptInitial(project.getId(), userId);
        }
    }

    public List<ProjectSummaryDto> mine(String me, ProjectStatus status) {
        List<String> orgs = organizationAccess.organizationsWith(me, Permission.PROJECTS_MANAGE);
        Criteria c = new Criteria().orOperator(
                Criteria.where("members").elemMatch(Criteria.where("userId").is(me).and("status").ne(MemberStatus.REMOVED)),
                Criteria.where("organizationId").in(orgs));
        if (status != null) {
            c = new Criteria().andOperator(Criteria.where("status").is(status), c);
        }
        List<Project> list = mongo.find(Query.query(c).with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(200), Project.class);
        Map<String, List<Task>> byProject = tasks.findByProjectIdIn(list.stream().map(Project::getId).toList()).stream()
                .collect(Collectors.groupingBy(Task::getProjectId));
        return list.stream().map(p -> {
            List<Task> own = byProject.getOrDefault(p.getId(), List.of());
            return new ProjectSummaryDto(p.getId(), p.getName(), p.getStatus(), p.getDueDate(), p.activeMemberIds().size(),
                    own.size(), done(own), p.member(me).map(ProjectMember::getStatus).orElse(MemberStatus.ACTIVE),
                    p.getCreatedAt());
        }).toList();
    }

    public ProjectDto get(String me, String id) {
        Grant g = access.requireAccess(id, me);
        Project p = g.project();
        List<Task> all = g.active() ? tasks.findByProjectIdOrderByCreatedAt(id) : List.of();
        List<MemberInfoDto> team = List.of();
        if (g.active()) {
            Map<String, PersonDto> people = directory.byIds(p.getMembers().stream().map(ProjectMember::getUserId).toList());
            team = p.getMembers().stream().filter(m -> m.getStatus() != MemberStatus.REMOVED)
                    .map(m -> new MemberInfoDto(people.getOrDefault(m.getUserId(), UserDirectory.unknown(m.getUserId())),
                            m.getRole(), m.getTitle(), m.getPermissions(), m.getStatus(), m.getJoinedAt()))
                    .toList();
        }
        return new ProjectDto(p.getId(), p.getName(), p.getDescription(), p.getStatus(), p.getDueDate(),
                p.getOpportunityId(), p.getOrganizationId(), p.getOwnerId(), team,
                g.active() ? MemberStatus.ACTIVE : MemberStatus.PENDING,
                g.member() == null ? null : g.member().getRole(), g.permissions(),
                all.size(), done(all), p.getCreatedAt(), p.getFinishedAt());
    }

    public ProjectDto update(String me, String id, UpdateProjectRequest req) {
        Project p = requireManager(me, id);
        ProjectAccess.requireOpen(p);
        if (req.name() != null) p.setName(req.name().trim());
        if (req.description() != null) p.setDescription(req.description().trim());
        if (req.dueDate() != null) p.setDueDate(req.dueDate());
        projects.save(p);
        audit.project(id, me, "PROJECT_UPDATED", "Datos del proyecto actualizados");
        return get(me, id);
    }

    /** Finaliza el proyecto y abre las valoraciones. Con tareas abiertas exige confirmación (force). */
    public ProjectDto finish(String me, String id, boolean force) {
        Project p = requireManager(me, id);
        ProjectAccess.requireOpen(p);
        if (deliverables.existsByProjectIdAndState(id, DeliverableState.SUBMITTED)) {
            throw ApiException.conflict("PENDING_DELIVERABLES", "Hay entregas pendientes de revisar");
        }
        List<Task> all = tasks.findByProjectIdOrderByCreatedAt(id);
        if (!force && done(all) < all.size()) {
            throw ApiException.conflict("OPEN_TASKS", "Todavía hay tareas sin completar");
        }
        // Quien no llegó a aceptar las condiciones no participó.
        List<String> neverJoined = p.getMembers().stream()
                .filter(m -> m.getStatus() == MemberStatus.PENDING).map(ProjectMember::getUserId).toList();
        p.getMembers().stream().filter(m -> m.getStatus() == MemberStatus.PENDING)
                .forEach(m -> m.setStatus(MemberStatus.REMOVED));
        p.setStatus(ProjectStatus.FINISHED);
        p.setFinishedAt(Instant.now());
        projects.save(p);
        neverJoined.forEach(u -> agreements.closePending(id, u));
        if (p.getOpportunityId() != null) {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(p.getOpportunityId())
                            .and("status").in(OpportunityStatus.OPEN, OpportunityStatus.FILLED)),
                    new Update().set("status", OpportunityStatus.CLOSED), Opportunity.class);
        }
        audit.project(id, me, "PROJECT_FINISHED", "Proyecto finalizado");
        for (String member : p.activeMemberIds()) {
            if (!member.equals(me)) {
                notifications.send(member, NotificationType.PROJECT,
                        p.getName() + " ha finalizado. Ya puedes valorar a tu equipo", "/proyectos/" + id);
            }
        }
        return get(me, id);
    }

    // ---------------------------------------------------------------- equipo

    public ProjectDto invite(String me, String id, AddMemberRequest req) {
        Project p = access.require(id, me, ProjectPermission.TEAM_MANAGE).project();
        ProjectAccess.requireOpen(p);
        users.requireActive(req.userId());
        if (contacts.isBlocked(me, req.userId())) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado");
        }
        addMember(id, req.userId(), me, req.title(), req.amountCents(), req.terms());
        return get(me, id);
    }

    /** Nadie puede cambiar sus propios permisos ni conceder uno que no tenga. */
    public ProjectDto updateMember(String me, String id, String userId, UpdateMemberRequest req) {
        Grant g = access.require(id, me, ProjectPermission.TEAM_MANAGE);
        ProjectAccess.requireOpen(g.project());
        ProjectMember m = requireMember(g.project(), userId);
        if (userId.equals(me) || m.getRole() == ProjectRole.LEAD) {
            throw ApiException.forbidden("MEMBER_PROTECTED", "No puedes modificar los permisos de esta persona");
        }
        if (req.title() != null) m.setTitle(req.title().trim());
        if (req.permissions() != null) {
            Set<ProjectPermission> changed = new HashSet<>(req.permissions());
            changed.addAll(m.getPermissions());
            changed.removeIf(x -> req.permissions().contains(x) && m.getPermissions().contains(x));
            if (!g.permissions().containsAll(changed)) {
                throw ApiException.forbidden("PERMISSION_ESCALATION", "No puedes cambiar permisos que tú no tienes");
            }
            m.setPermissions(new HashSet<>(req.permissions()));
        }
        projects.save(g.project());
        audit.project(id, me, "MEMBER_UPDATED", "Permisos o función actualizados: " + directory.one(userId).displayName());
        return get(me, id);
    }

    /** Expulsar a un miembro o salir del proyecto. El responsable no puede salir. */
    public void removeMember(String me, String id, String userId) {
        Grant g = userId.equals(me) ? access.requireAccess(id, me) : access.require(id, me, ProjectPermission.TEAM_MANAGE);
        ProjectAccess.requireOpen(g.project());
        ProjectMember m = requireMember(g.project(), userId);
        if (m.getRole() == ProjectRole.LEAD) {
            throw ApiException.forbidden("MEMBER_PROTECTED", "El responsable no puede salir del proyecto");
        }
        agreements.leave(g.project(), userId, me);
        if (!userId.equals(me)) {
            notifications.send(userId, NotificationType.PROJECT, "Ya no formas parte de " + g.project().getName(), "/proyectos");
        }
    }

    private void addMember(String projectId, String userId, String proposedBy, String title, long amount, String terms) {
        Project p = projects.findById(projectId).orElseThrow();
        if (p.member(userId).isPresent()) {
            throw ApiException.conflict("ALREADY_MEMBER", "Esa persona ya está en el proyecto");
        }
        p.getMembers().removeIf(m -> m.getUserId().equals(userId)); // participación anterior ya cerrada
        ProjectMember m = new ProjectMember();
        m.setUserId(userId);
        m.setTitle(title == null || title.isBlank() ? "Colaborador" : title.trim());
        p.getMembers().add(m);
        projects.save(p);
        agreements.propose(p, userId, proposedBy, amount, terms);
        audit.project(projectId, proposedBy, "MEMBER_ADDED", "Se incorpora " + directory.one(userId).displayName());
    }

    // ---------------------------------------------------------------- utilidades

    private Project requireManager(String me, String id) {
        Grant g = access.requireActive(id, me);
        if (!g.manager()) {
            throw ApiException.forbidden("MISSING_PERMISSION", "Solo el responsable puede hacer esto");
        }
        return g.project();
    }

    private static ProjectMember requireMember(Project p, String userId) {
        return p.member(userId).orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Miembro no encontrado"));
    }

    private static Project newProject(String ownerId, String orgId, String name, String description, LocalDate dueDate) {
        Project p = new Project();
        p.setOwnerId(ownerId);
        p.setOrganizationId(orgId);
        p.setName(name.trim());
        p.setDescription(description == null ? null : description.trim());
        p.setDueDate(dueDate);
        ProjectMember lead = new ProjectMember();
        lead.setUserId(ownerId);
        lead.setRole(ProjectRole.LEAD);
        lead.setTitle("Responsable");
        lead.setPermissions(EnumSet.allOf(ProjectPermission.class));
        lead.setStatus(MemberStatus.ACTIVE);
        lead.setJoinedAt(Instant.now());
        p.getMembers().add(lead);
        return p;
    }

    private static int done(List<Task> list) {
        return (int) list.stream().filter(t -> t.getState() == TaskState.DONE).count();
    }
}
