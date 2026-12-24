package com.devown.opportunity;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.opportunity.dto.AcceptRequest;
import com.devown.opportunity.dto.ApplicationDto;
import com.devown.opportunity.dto.ApplyRequest;
import com.devown.opportunity.dto.InviteRequest;
import com.devown.opportunity.model.Application;
import com.devown.opportunity.model.ApplicationKind;
import com.devown.opportunity.model.ApplicationState;
import com.devown.opportunity.model.Opportunity;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.project.ProjectService;
import com.devown.project.event.MemberLeftEvent;
import com.devown.user.ContactChecker;
import com.devown.user.UserDirectory;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Solicitudes e invitaciones. Al aceptarlas la persona entra en el proyecto. */
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applications;
    private final OpportunityService opportunities;
    private final ProjectService projects;
    private final UserService users;
    private final UserDirectory directory;
    private final ContactChecker contacts;
    private final NotificationService notifications;
    private final AuditService audit;
    private final MongoTemplate mongo;

    public ApplicationDto apply(String me, String opportunityId, ApplyRequest req) {
        Opportunity o = opportunities.requireVisible(me, opportunityId);
        requireOpen(o);
        if (opportunities.canManage(me, o) || o.getPublisherId().equals(me)) {
            throw ApiException.conflict("OWN_OPPORTUNITY", "No puedes solicitar participar en tu propia oportunidad");
        }
        Application a = pending(o, me, me, ApplicationKind.REQUEST, req.message());
        a.setPortfolioUrl(req.portfolioUrl() == null || req.portfolioUrl().isBlank() ? null : req.portfolioUrl().trim());
        a.setRoleTitle(req.roleTitle());
        a.setAmountCents(req.amountCents());
        a = save(a);
        notifications.send(o.getPublisherId(), NotificationType.APPLICATION,
                name(me) + " solicita participar en " + o.getTitle(), "/solicitudes");
        return toDto(me, a);
    }

    public ApplicationDto invite(String me, String opportunityId, InviteRequest req) {
        Opportunity o = opportunities.requireManage(me, opportunityId);
        requireOpen(o);
        users.requireActive(req.userId());
        if (req.userId().equals(me) || req.userId().equals(o.getPublisherId())) {
            throw ApiException.badRequest("SELF_ACTION", "Esa persona ya es responsable de la oportunidad");
        }
        if (contacts.isBlocked(me, req.userId())) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado");
        }
        Application a = pending(o, req.userId(), me, ApplicationKind.INVITATION, req.message());
        a.setRoleTitle(req.roleTitle().trim());
        a.setAmountCents(req.amountCents());
        a.setTerms(req.terms());
        a = save(a);
        notifications.send(req.userId(), NotificationType.APPLICATION,
                name(me) + " te invita a colaborar en " + o.getTitle(), "/solicitudes");
        return toDto(me, a);
    }

    public ApplicationDto accept(String me, String id, AcceptRequest req) {
        Application a = getOrThrow(id);
        Opportunity o = opportunities.getOrThrow(a.getOpportunityId());
        requireResponder(me, a, o);
        transition(id, ApplicationState.PENDING, ApplicationState.ACCEPTED);
        if (!opportunities.takeSlot(o.getId())) {
            transition(id, ApplicationState.ACCEPTED, ApplicationState.PENDING);
            throw ApiException.conflict("NO_FREE_SLOTS", "La oportunidad ya no tiene plazas libres");
        }
        try {
            boolean invitation = a.getKind() == ApplicationKind.INVITATION;
            String title = invitation || req == null || req.roleTitle() == null ? a.getRoleTitle() : req.roleTitle();
            Long amount = invitation || req == null || req.amountCents() == null ? a.getAmountCents() : req.amountCents();
            String terms = invitation || req == null ? a.getTerms() : req.terms();
            // Quien responde a una solicitud propone las condiciones; en una invitación ya están propuestas.
            projects.joinFromOpportunity(o, a.getUserId(), invitation ? a.getCreatedBy() : me,
                    title, amount == null ? 0 : amount, terms, invitation);
        } catch (RuntimeException e) {
            opportunities.releaseSlot(o.getId());
            transition(id, ApplicationState.ACCEPTED, ApplicationState.PENDING);
            throw e;
        }
        mongo.updateFirst(byId(id), new Update().set("agreementVersion", 1), Application.class);
        audit.log(me, "APPLICATION_ACCEPTED", id, "Solicitud o invitación aceptada");
        notifications.send(a.getKind() == ApplicationKind.INVITATION ? a.getCreatedBy() : a.getUserId(),
                NotificationType.APPLICATION, name(me) + " ha aceptado tu "
                        + (a.getKind() == ApplicationKind.INVITATION ? "invitación" : "solicitud") + " en " + o.getTitle(),
                "/proyectos");
        return toDto(me, getOrThrow(id));
    }

    public ApplicationDto reject(String me, String id) {
        Application a = getOrThrow(id);
        Opportunity o = opportunities.getOrThrow(a.getOpportunityId());
        requireResponder(me, a, o);
        transition(id, ApplicationState.PENDING, ApplicationState.REJECTED);
        notifications.send(a.getCreatedBy(), NotificationType.APPLICATION,
                (a.getKind() == ApplicationKind.INVITATION ? "Han rechazado tu invitación en " : "Han rechazado tu solicitud en ")
                        + o.getTitle(), "/solicitudes");
        return toDto(me, getOrThrow(id));
    }

    public ApplicationDto cancel(String me, String id) {
        Application a = getOrThrow(id);
        if (!canCancel(me, a, opportunities.getOrThrow(a.getOpportunityId()))) {
            throw notFound();
        }
        transition(id, ApplicationState.PENDING, ApplicationState.CANCELLED);
        return toDto(me, getOrThrow(id));
    }

    /** Lo que me afecta como profesional: solicitudes que he enviado e invitaciones que he recibido. */
    public PageResponse<ApplicationDto> mine(String me, PageParams params) {
        return page(me, applications.findByUserId(me, newest(params)), params);
    }

    /** Las de las oportunidades que gestiono. */
    public PageResponse<ApplicationDto> managed(String me, PageParams params) {
        return page(me, applications.findByOpportunityIdIn(opportunities.managedIds(me), newest(params)), params);
    }

    public PageResponse<ApplicationDto> ofOpportunity(String me, String opportunityId, PageParams params) {
        opportunities.requireManage(me, opportunityId);
        return page(me, applications.findByOpportunityId(opportunityId, newest(params)), params);
    }

    /** Al salir del equipo se libera la plaza y se permite volver a solicitar. */
    @EventListener
    public void onMemberLeft(MemberLeftEvent event) {
        if (event.opportunityId() == null) {
            return;
        }
        Application before = mongo.findAndModify(
                Query.query(Criteria.where("activeKey").is(OpportunityService.key(event.opportunityId(), event.userId()))
                        .and("state").is(ApplicationState.ACCEPTED)),
                new Update().set("state", ApplicationState.ENDED).unset("activeKey"), Application.class);
        if (before != null) {
            opportunities.releaseSlot(event.opportunityId());
        }
    }

    // ---------------------------------------------------------------- utilidades

    private Application pending(Opportunity o, String userId, String createdBy, ApplicationKind kind, String message) {
        Application a = new Application();
        a.setOpportunityId(o.getId());
        a.setUserId(userId);
        a.setCreatedBy(createdBy);
        a.setKind(kind);
        a.setMessage(message.trim());
        a.setActiveKey(OpportunityService.key(o.getId(), userId));
        return a;
    }

    private Application save(Application a) {
        if (applications.findByActiveKey(a.getActiveKey()).isPresent()) {
            throw duplicated();
        }
        try {
            return applications.save(a);
        } catch (DuplicateKeyException e) {
            throw duplicated();
        }
    }

    /** Cambio de estado atómico: solo una petición puede responder. */
    private void transition(String id, ApplicationState from, ApplicationState to) {
        Update update = new Update().set("state", to).set("updatedAt", Instant.now());
        if (to != ApplicationState.PENDING && to != ApplicationState.ACCEPTED) {
            update.unset("activeKey");
        }
        if (mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("state").is(from)),
                update, Application.class).getMatchedCount() == 0) {
            throw ApiException.conflict("ALREADY_ANSWERED", "Esta solicitud ya no está pendiente");
        }
    }

    private boolean canRespond(String me, Application a, Opportunity o) {
        return a.getKind() == ApplicationKind.INVITATION ? a.getUserId().equals(me) : opportunities.canManage(me, o);
    }

    private boolean canCancel(String me, Application a, Opportunity o) {
        return a.getKind() == ApplicationKind.REQUEST ? a.getUserId().equals(me) : opportunities.canManage(me, o);
    }

    private void requireResponder(String me, Application a, Opportunity o) {
        if (!canRespond(me, a, o)) {
            if (canCancel(me, a, o)) {
                throw ApiException.forbidden("MISSING_PERMISSION", "Debe responder la otra parte");
            }
            throw notFound();
        }
    }

    private static void requireOpen(Opportunity o) {
        if (o.getStatus() != OpportunityStatus.OPEN) {
            throw ApiException.conflict("OPPORTUNITY_CLOSED", "La oportunidad ya no admite solicitudes");
        }
    }

    private Application getOrThrow(String id) {
        return applications.findById(id).orElseThrow(ApplicationService::notFound);
    }

    private String name(String userId) {
        return directory.one(userId).displayName();
    }

    private static Pageable newest(PageParams params) {
        return params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("_id").is(id));
    }

    private PageResponse<ApplicationDto> page(String me, Page<Application> page, PageParams params) {
        return PageResponse.of(toDtos(me, page.getContent()), params, page.getTotalElements());
    }

    private ApplicationDto toDto(String me, Application a) {
        return toDtos(me, List.of(a)).get(0);
    }

    private List<ApplicationDto> toDtos(String me, List<Application> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream().map(Application::getUserId).toList());
        Map<String, Opportunity> byId = mongo.find(Query.query(Criteria.where("_id")
                        .in(list.stream().map(Application::getOpportunityId).distinct().toList())), Opportunity.class).stream()
                .collect(Collectors.toMap(Opportunity::getId, Function.identity()));
        return list.stream().filter(a -> byId.containsKey(a.getOpportunityId())).map(a -> {
            Opportunity o = byId.get(a.getOpportunityId());
            boolean isPending = a.getState() == ApplicationState.PENDING;
            return new ApplicationDto(a.getId(), o.getId(), o.getTitle(),
                    people.getOrDefault(a.getUserId(), UserDirectory.unknown(a.getUserId())), a.getKind(), a.getState(),
                    a.getMessage(), a.getPortfolioUrl(), a.getRoleTitle(), a.getAmountCents(), a.getTerms(),
                    isPending && canRespond(me, a, o), isPending && canCancel(me, a, o),
                    a.getState() == ApplicationState.ACCEPTED ? o.getProjectId() : null, a.getCreatedAt());
        }).toList();
    }

    private static ApiException duplicated() {
        return ApiException.conflict("APPLICATION_EXISTS", "Ya hay una solicitud o invitación activa para esta persona");
    }

    private static ApiException notFound() {
        return ApiException.notFound("APPLICATION_NOT_FOUND", "Solicitud no encontrada");
    }
}
