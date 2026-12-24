package com.devown.project;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.plan.PlanService;
import com.devown.project.ProjectAccess.Grant;
import com.devown.project.dto.ProjectDtos.AgreementDto;
import com.devown.project.dto.ProjectDtos.AgreementRequest;
import com.devown.project.event.MemberLeftEvent;
import com.devown.project.event.TeamChangedEvent;
import com.devown.project.model.Agreement;
import com.devown.project.model.AgreementStatus;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectMember;
import com.devown.project.model.ProjectPermission;
import com.devown.project.model.ProjectRole;
import com.devown.project.model.Task;
import com.devown.project.model.TaskState;
import com.devown.user.UserDirectory;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AgreementService {

    private final AgreementRepository agreements;
    private final ProjectRepository projects;
    private final ProjectAccess access;
    private final PlanService plans;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final MongoTemplate mongo;

    /** Los importes solo los ve cada interesado y quien gestiona los acuerdos. */
    public List<AgreementDto> list(String me, String projectId) {
        Grant g = access.requireAccess(projectId, me);
        List<Agreement> list = g.has(ProjectPermission.AGREEMENTS_MANAGE)
                ? agreements.findByProjectIdOrderByCreatedAtDesc(projectId)
                : agreements.findByProjectIdAndUserIdOrderByVersionDesc(projectId, me);
        List<String> ids = list.stream().flatMap(a -> Stream.of(a.getUserId(), a.getProposedBy())).toList();
        Map<String, PersonDto> people = directory.byIds(ids);
        return list.stream().map(a -> new AgreementDto(a.getId(),
                people.getOrDefault(a.getUserId(), UserDirectory.unknown(a.getUserId())), a.getVersion(),
                a.getAmountCents(), a.getTerms(), a.getStatus(),
                people.getOrDefault(a.getProposedBy(), UserDirectory.unknown(a.getProposedBy())),
                a.getStatus() == AgreementStatus.PROPOSED && canRespond(me, a, g),
                a.getCreatedAt(), a.getRespondedAt())).toList();
    }

    /** Propone un cambio de condiciones. Puede hacerlo cualquiera de las dos partes y acepta la otra. */
    public List<AgreementDto> proposeChange(String me, String projectId, AgreementRequest req) {
        Grant g = access.requireActive(projectId, me);
        ProjectAccess.requireOpen(g.project());
        if (!req.userId().equals(me) && !g.has(ProjectPermission.AGREEMENTS_MANAGE)) {
            throw ApiException.forbidden("MISSING_PERMISSION", "Solo puedes proponer cambios en tu propio acuerdo");
        }
        ProjectMember member = g.project().member(req.userId())
                .orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Miembro no encontrado"));
        if (member.getRole() == ProjectRole.LEAD) {
            throw ApiException.badRequest("LEAD_WITHOUT_AGREEMENT", "El responsable no tiene acuerdo consigo mismo");
        }
        if (member.getStatus() == MemberStatus.ACTIVE) {
            plans.requirePro(me, g.project().getOrganizationId(), "Proponer cambios en un acuerdo ya aceptado");
        }
        propose(g.project(), req.userId(), me, req.amountCents(), req.terms());
        return list(me, projectId);
    }

    public List<AgreementDto> respond(String me, String projectId, String agreementId, boolean accepted) {
        Grant g = access.requireAccess(projectId, me);
        ProjectAccess.requireOpen(g.project());
        Agreement a = agreements.findByIdAndProjectId(agreementId, projectId)
                .filter(x -> x.getUserId().equals(me) || g.has(ProjectPermission.AGREEMENTS_MANAGE))
                .orElseThrow(() -> ApiException.notFound("AGREEMENT_NOT_FOUND", "Acuerdo no encontrado"));
        if (!canRespond(me, a, g)) {
            throw ApiException.forbidden("MISSING_PERMISSION", "Debe responder la otra parte");
        }
        close(a, me, accepted ? AgreementStatus.ACCEPTED : AgreementStatus.REJECTED);
        ProjectMember member = g.project().member(a.getUserId()).orElseThrow();
        if (accepted) {
            supersede(projectId, a.getUserId(), a.getId(), AgreementStatus.ACCEPTED);
            activate(projectId, a.getUserId());
            audit.project(projectId, me, "AGREEMENT_ACCEPTED", "Condiciones aceptadas (versión " + a.getVersion() + ")");
        } else {
            audit.project(projectId, me, "AGREEMENT_REJECTED", "Condiciones rechazadas (versión " + a.getVersion() + ")");
            if (member.getStatus() == MemberStatus.PENDING && a.getUserId().equals(me)) {
                leave(g.project(), me, me);
            }
        }
        notifications.send(a.getProposedBy(), NotificationType.AGREEMENT, directory.one(me).displayName()
                + (accepted ? " ha aceptado" : " ha rechazado") + " las condiciones en " + g.project().getName(),
                "/proyectos/" + projectId);
        return accepted || member.getStatus() == MemberStatus.ACTIVE ? list(me, projectId) : List.of();
    }

    // ---------------------------------------------------------------- uso interno del módulo

    /** Crea una versión nueva y descarta la propuesta anterior sin responder. */
    Agreement propose(Project p, String userId, String proposedBy, long amountCents, String terms) {
        supersede(p.getId(), userId, null, AgreementStatus.PROPOSED);
        int version = agreements.findByProjectIdAndUserIdOrderByVersionDesc(p.getId(), userId).stream()
                .findFirst().map(a -> a.getVersion() + 1).orElse(1);
        Agreement a = new Agreement();
        a.setProjectId(p.getId());
        a.setUserId(userId);
        a.setVersion(version);
        a.setAmountCents(amountCents);
        a.setTerms(terms == null || terms.isBlank() ? null : terms.trim());
        a.setProposedBy(proposedBy);
        a = agreements.save(a);
        audit.project(p.getId(), proposedBy, "AGREEMENT_PROPOSED", "Condiciones propuestas (versión " + version + ")");
        String recipient = proposedBy.equals(userId) ? p.getOwnerId() : userId;
        notifications.send(recipient, NotificationType.AGREEMENT,
                "Tienes condiciones por revisar en " + p.getName(), "/proyectos/" + p.getId());
        return a;
    }

    void acceptInitial(String projectId, String userId) {
        Agreement a = agreements.findByProjectIdAndUserIdOrderByVersionDesc(projectId, userId).get(0);
        close(a, userId, AgreementStatus.ACCEPTED);
        activate(projectId, userId);
        audit.project(projectId, userId, "AGREEMENT_ACCEPTED", "Condiciones aceptadas con la invitación");
    }

    void closePending(String projectId, String userId) {
        supersede(projectId, userId, null, AgreementStatus.PROPOSED);
    }

    void leave(Project stale, String userId, String actorId) {
        Project p = projects.findById(stale.getId()).orElseThrow();
        ProjectMember m = p.member(userId).orElseThrow();
        m.setStatus(MemberStatus.REMOVED);
        projects.save(p);
        closePending(p.getId(), userId);
        // Sus tareas sin terminar quedan libres para el resto del equipo.
        mongo.updateMulti(Query.query(Criteria.where("projectId").is(p.getId()).and("assigneeId").is(userId)
                .and("state").ne(TaskState.DONE)), new Update().unset("assigneeId"), Task.class);
        audit.project(p.getId(), actorId, "MEMBER_LEFT", directory.one(userId).displayName() + " ya no está en el equipo");
        events.publishEvent(new MemberLeftEvent(p.getId(), p.getOpportunityId(), userId));
        events.publishEvent(new TeamChangedEvent(p));
    }

    private void activate(String projectId, String userId) {
        Project p = projects.findById(projectId).orElseThrow();
        ProjectMember m = p.member(userId).orElseThrow();
        if (m.getStatus() == MemberStatus.PENDING) {
            m.setStatus(MemberStatus.ACTIVE);
            m.setJoinedAt(Instant.now());
            projects.save(p);
            events.publishEvent(new TeamChangedEvent(p));
        }
    }

    private void close(Agreement a, String by, AgreementStatus status) {
        var result = mongo.updateFirst(
                Query.query(Criteria.where("_id").is(a.getId()).and("status").is(AgreementStatus.PROPOSED)),
                new Update().set("status", status).set("respondedBy", by).set("respondedAt", Instant.now()), Agreement.class);
        if (result.getMatchedCount() == 0) {
            throw ApiException.conflict("ALREADY_ANSWERED", "Estas condiciones ya no están pendientes");
        }
    }

    private void supersede(String projectId, String userId, String exceptId, AgreementStatus current) {
        Criteria c = Criteria.where("projectId").is(projectId).and("userId").is(userId).and("status").is(current);
        if (exceptId != null) {
            c = c.and("_id").ne(exceptId);
        }
        mongo.updateMulti(Query.query(c), new Update().set("status", AgreementStatus.SUPERSEDED), Agreement.class);
    }

    /** Responde siempre la parte que no hizo la propuesta. */
    private static boolean canRespond(String me, Agreement a, Grant g) {
        if (a.getProposedBy().equals(me)) {
            return false;
        }
        return a.getProposedBy().equals(a.getUserId())
                ? g.has(ProjectPermission.AGREEMENTS_MANAGE)
                : a.getUserId().equals(me);
    }
}
