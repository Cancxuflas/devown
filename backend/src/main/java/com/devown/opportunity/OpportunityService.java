package com.devown.opportunity;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.opportunity.dto.OpportunityDto;
import com.devown.opportunity.dto.OpportunityFilter;
import com.devown.opportunity.dto.OpportunityRequest;
import com.devown.opportunity.model.Application;
import com.devown.opportunity.model.ApplicationState;
import com.devown.opportunity.model.Opportunity;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.opportunity.model.OpportunityVisibility;
import com.devown.organization.MembershipRepository;
import com.devown.organization.OrganizationAccess;
import com.devown.organization.OrganizationRepository;
import com.devown.organization.model.Membership;
import com.devown.organization.model.MembershipStatus;
import com.devown.organization.model.Organization;
import com.devown.organization.model.Permission;
import com.devown.plan.PlanService;
import com.devown.user.ContactChecker;
import com.devown.user.UserDirectory;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OpportunityService {

    private final OpportunityRepository opportunities;
    private final ApplicationRepository applications;
    private final OrganizationAccess organizationAccess;
    private final OrganizationRepository organizations;
    private final MembershipRepository memberships;
    private final ContactChecker contacts;
    private final UserDirectory directory;
    private final PlanService plans;
    private final AuditService audit;
    private final MongoTemplate mongo;

    public OpportunityDto create(String me, OpportunityRequest req) {
        String orgId = blankToNull(req.organizationId());
        if (orgId != null) {
            organizationAccess.require(orgId, me, Permission.OPPORTUNITIES_PUBLISH);
        }
        plans.requireRoomForProject(me, orgId);
        Opportunity o = new Opportunity();
        o.setPublisherId(me);
        o.setOrganizationId(orgId);
        o.setFreeSlots(req.slots());
        apply(o, req);
        o = opportunities.save(o);
        audit.log(me, "OPPORTUNITY_PUBLISHED", o.getId(), "Oportunidad publicada: " + o.getTitle());
        return toDto(me, o);
    }

    public OpportunityDto update(String me, String id, OpportunityRequest req) {
        Opportunity o = requireManage(me, id);
        if (o.getStatus() == OpportunityStatus.CLOSED) {
            throw ApiException.conflict("OPPORTUNITY_CLOSED", "La oportunidad está cerrada");
        }
        int taken = o.getSlots() - o.getFreeSlots();
        if (req.slots() < taken) {
            throw ApiException.conflict("SLOTS_TAKEN", "Ya hay " + taken + " plazas ocupadas");
        }
        // Se actualiza campo a campo para no pisar una plaza que se esté ocupando a la vez.
        int delta = req.slots() - o.getSlots();
        apply(o, req);
        Update update = new Update()
                .set("title", o.getTitle()).set("description", o.getDescription()).set("sector", o.getSector())
                .set("skills", o.getSkills()).set("budgetCents", o.getBudgetCents()).set("remote", o.isRemote())
                .set("location", o.getLocation()).set("dueDate", o.getDueDate()).set("visibility", o.getVisibility())
                .set("updatedAt", Instant.now()).inc("slots", delta).inc("freeSlots", delta);
        var result = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("freeSlots").gte(-delta)),
                update, Opportunity.class);
        if (result.getMatchedCount() == 0) {
            throw ApiException.conflict("SLOTS_TAKEN", "Se acaba de ocupar una plaza, revisa el número");
        }
        syncFilled(id);
        return toDto(me, getOrThrow(id));
    }

    public OpportunityDto close(String me, String id) {
        requireManage(me, id);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)
                        .and("status").in(OpportunityStatus.OPEN, OpportunityStatus.FILLED)),
                new Update().set("status", OpportunityStatus.CLOSED), Opportunity.class);
        audit.log(me, "OPPORTUNITY_CLOSED", id, "Oportunidad cerrada");
        return toDto(me, getOrThrow(id));
    }

    public OpportunityDto get(String me, String id) {
        return toDto(me, requireVisible(me, id));
    }

    /** Oportunidades abiertas que puedo ver, con filtros (RF04) y, si se pide, ordenadas por compatibilidad. */
    public PageResponse<OpportunityDto> search(String me, OpportunityFilter f, boolean bestMatch, PageParams params) {
        List<Criteria> all = new ArrayList<>();
        all.add(Criteria.where("status").is(OpportunityStatus.OPEN));
        all.add(Criteria.where("publisherId").nin(contacts.blockedWith(me)));
        all.add(new Criteria().orOperator(
                Criteria.where("visibility").is(OpportunityVisibility.PUBLIC),
                Criteria.where("publisherId").is(me),
                Criteria.where("visibility").is(OpportunityVisibility.CONTACTS)
                        .and("publisherId").in(contacts.contactIds(me)),
                Criteria.where("visibility").is(OpportunityVisibility.ORGANIZATION)
                        .and("organizationId").in(myOrganizations(me))));
        if (hasText(f.q())) {
            String regex = java.util.regex.Pattern.quote(f.q().trim());
            all.add(new Criteria().orOperator(
                    Criteria.where("title").regex(regex, "i"),
                    Criteria.where("description").regex(regex, "i"),
                    Criteria.where("sector").regex(regex, "i"),
                    Criteria.where("skills").regex(regex, "i")));
        }
        List<String> skills = UserService.normalizeSkills(f.skills());
        if (!skills.isEmpty()) {
            all.add(Criteria.where("skills").in(skills));
        }
        if (hasText(f.sector())) {
            all.add(Criteria.where("sector").regex("^" + java.util.regex.Pattern.quote(f.sector().trim()) + "$", "i"));
        }
        if (f.remote() != null) {
            all.add(Criteria.where("remote").is(f.remote()));
        }
        if (f.minBudget() != null || f.maxBudget() != null) {
            plans.requirePro(me, null, "El filtro por presupuesto");
            Criteria budget = Criteria.where("budgetCents");
            if (f.minBudget() != null) budget.gte(f.minBudget());
            if (f.maxBudget() != null) budget.lte(f.maxBudget());
            all.add(budget);
        }
        Criteria criteria = new Criteria().andOperator(all);
        return bestMatch ? pageByMatch(me, criteria, params) : page(me, criteria, params);
    }

    /** Las que he publicado y las de organizaciones donde puedo gestionarlas. */
    public PageResponse<OpportunityDto> mine(String me, PageParams params) {
        return page(me, managedCriteria(me), params);
    }

    List<String> managedIds(String me) {
        Query query = Query.query(managedCriteria(me));
        query.fields().include("_id");
        return mongo.find(query, Opportunity.class).stream().map(Opportunity::getId).toList();
    }

    // ---------------------------------------------------------------- permisos

    public boolean canManage(String me, Opportunity o) {
        if (o.getOrganizationId() == null) {
            return o.getPublisherId().equals(me);
        }
        return organizationAccess.can(o.getOrganizationId(), me, Permission.OPPORTUNITIES_PUBLISH);
    }

    Opportunity requireManage(String me, String id) {
        Opportunity o = requireVisible(me, id);
        if (!canManage(me, o)) {
            throw ApiException.forbidden("MISSING_PERMISSION", "No puedes gestionar esta oportunidad");
        }
        return o;
    }

    /** Si el usuario no puede verla se responde 404. Quien tiene una solicitud o invitación sigue viéndola. */
    public Opportunity requireVisible(String me, String id) {
        Opportunity o = getOrThrow(id);
        if (canManage(me, o)) {
            return o;
        }
        boolean visible = o.getStatus() != OpportunityStatus.REMOVED
                && !contacts.isBlocked(me, o.getPublisherId())
                && (switch (o.getVisibility()) {
                    case PUBLIC -> true;
                    case CONTACTS -> contacts.areContacts(me, o.getPublisherId());
                    case ORGANIZATION -> o.getOrganizationId() != null && myOrganizations(me).contains(o.getOrganizationId());
                } || applications.findByActiveKey(key(id, me)).isPresent());
        if (!visible) {
            throw notFound();
        }
        return o;
    }

    Opportunity getOrThrow(String id) {
        return opportunities.findById(id).orElseThrow(OpportunityService::notFound);
    }

    static String key(String opportunityId, String userId) {
        return opportunityId + ":" + userId;
    }

    // ---------------------------------------------------------------- plazas

    /** Ocupa una plaza de forma atómica: dos aceptaciones simultáneas no pueden superar el límite. */
    boolean takeSlot(String id) {
        Opportunity before = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(id).and("status").is(OpportunityStatus.OPEN).and("freeSlots").gt(0)),
                new Update().inc("freeSlots", -1), Opportunity.class);
        if (before != null) {
            syncFilled(id);
        }
        return before != null;
    }

    void releaseSlot(String id) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), new Update().inc("freeSlots", 1), Opportunity.class);
        syncFilled(id);
    }

    public void moderate(String id) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().set("status", OpportunityStatus.REMOVED), Opportunity.class);
    }

    private void syncFilled(String id) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)
                        .and("status").is(OpportunityStatus.OPEN).and("freeSlots").lte(0)),
                new Update().set("status", OpportunityStatus.FILLED), Opportunity.class);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)
                        .and("status").is(OpportunityStatus.FILLED).and("freeSlots").gt(0)),
                new Update().set("status", OpportunityStatus.OPEN), Opportunity.class);
    }

    // ---------------------------------------------------------------- utilidades

    private Criteria managedCriteria(String me) {
        List<String> orgs = myOrganizations(me).stream()
                .filter(org -> organizationAccess.can(org, me, Permission.OPPORTUNITIES_PUBLISH)).toList();
        return new Criteria().andOperator(
                Criteria.where("status").ne(OpportunityStatus.REMOVED),
                new Criteria().orOperator(
                        Criteria.where("publisherId").is(me).and("organizationId").exists(false),
                        Criteria.where("organizationId").in(orgs)));
    }

    private Set<String> myOrganizations(String me) {
        return memberships.findByUserIdAndStatus(me, MembershipStatus.ACTIVE).stream()
                .map(Membership::getOrganizationId).collect(Collectors.toSet());
    }

    private void apply(Opportunity o, OpportunityRequest req) {
        OpportunityVisibility visibility = req.visibility() == null ? OpportunityVisibility.PUBLIC : req.visibility();
        if (visibility == OpportunityVisibility.ORGANIZATION && o.getOrganizationId() == null) {
            throw ApiException.badRequest("ORGANIZATION_REQUIRED", "Esa visibilidad necesita una organización");
        }
        o.setTitle(req.title().trim());
        o.setDescription(req.description().trim());
        o.setSector(blankToNull(req.sector()));
        o.setSkills(req.skills().stream().map(s -> s.trim().toLowerCase(Locale.ROOT)).distinct().toList());
        o.setBudgetCents(req.budgetCents());
        o.setSlots(req.slots());
        o.setRemote(req.remote());
        o.setLocation(blankToNull(req.location()));
        o.setDueDate(req.dueDate());
        o.setVisibility(visibility);
    }

    private PageResponse<OpportunityDto> page(String me, Criteria criteria, PageParams params) {
        Query query = Query.query(criteria);
        long total = mongo.count(query, Opportunity.class);
        query.with(params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(toDtos(me, mongo.find(query, Opportunity.class)), params, total);
    }

    /** Ordena por la proporción de habilidades pedidas que tengo y, a igualdad, por cuántas son y por fecha. */
    private PageResponse<OpportunityDto> pageByMatch(String me, Criteria criteria, PageParams params) {
        Document skills = new Document("$ifNull", List.of("$skills", List.of()));
        Document matched = new Document("$size", new Document("$setIntersection", List.of(skills, directory.skills(me))));
        Document ratio = new Document("$divide", List.of("$matched",
                new Document("$max", List.of(1, new Document("$size", skills)))));
        List<Opportunity> list = mongo.aggregate(Aggregation.newAggregation(Opportunity.class,
                Aggregation.match(criteria),
                context -> new Document("$addFields", new Document("matched", matched)),
                context -> new Document("$addFields", new Document("ratio", ratio)),
                context -> new Document("$sort", new Document("ratio", -1).append("matched", -1)
                        .append("createdAt", -1).append("_id", -1)),
                Aggregation.skip((long) params.page() * params.size()),
                Aggregation.limit(params.size())), Opportunity.class).getMappedResults();
        return PageResponse.of(toDtos(me, list), params, mongo.count(Query.query(criteria), Opportunity.class));
    }

    private OpportunityDto toDto(String me, Opportunity o) {
        return toDtos(me, List.of(o)).get(0);
    }

    private List<OpportunityDto> toDtos(String me, List<Opportunity> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream().map(Opportunity::getPublisherId).toList());
        Map<String, String> orgNames = organizations.findAllById(list.stream().map(Opportunity::getOrganizationId)
                        .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(Organization::getId, Organization::getName));
        Map<String, ApplicationState> mine = mongo.find(Query.query(Criteria.where("activeKey")
                        .in(list.stream().map(o -> key(o.getId(), me)).toList())), Application.class).stream()
                .collect(Collectors.toMap(Application::getOpportunityId, Application::getState));
        List<String> mySkills = directory.skills(me);
        return list.stream().map(o -> {
            boolean manage = canManage(me, o);
            boolean member = manage || mine.get(o.getId()) == ApplicationState.ACCEPTED;
            return new OpportunityDto(o.getId(), o.getTitle(), o.getDescription(), o.getSector(), o.getSkills(),
                    o.getBudgetCents(), o.getSlots(), o.getFreeSlots(), o.isRemote(), o.getLocation(), o.getDueDate(),
                    o.getVisibility(), o.getStatus(),
                    people.getOrDefault(o.getPublisherId(), UserDirectory.unknown(o.getPublisherId())),
                    o.getOrganizationId(), o.getOrganizationId() == null ? null : orgNames.get(o.getOrganizationId()),
                    manage, mine.get(o.getId()), member ? o.getProjectId() : null, o.getCreatedAt(),
                    manage ? null : o.getSkills().stream().filter(mySkills::contains).toList());
        }).toList();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String blankToNull(String s) {
        return hasText(s) ? s.trim() : null;
    }

    private static ApiException notFound() {
        return ApiException.notFound("OPPORTUNITY_NOT_FOUND", "Oportunidad no encontrada");
    }
}
