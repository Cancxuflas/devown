package com.devown.plan;

import com.devown.common.exception.ApiException;
import com.devown.opportunity.model.Opportunity;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.organization.OrganizationRepository;
import com.devown.organization.model.Membership;
import com.devown.organization.model.MembershipStatus;
import com.devown.organization.model.OrgPlan;
import com.devown.organization.model.Organization;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectStatus;
import com.devown.user.UserRepository;
import com.devown.user.model.UserPlan;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Límites de cada plan (no hay cobros en esta versión).
 * Free: hasta 3 oportunidades o proyectos propios activos, búsqueda básica y organizaciones de 3 miembros.
 * Pro: sin límite de proyectos, filtros por presupuesto, propuestas de cambio de acuerdo y estadísticas.
 * Business (organización): miembros ilimitados y roles personalizados.
 */
@Service
@RequiredArgsConstructor
public class PlanService {

    public static final int FREE_ACTIVE_LIMIT = 3;
    public static final int FREE_MEMBER_LIMIT = 3;

    private final UserRepository users;
    private final OrganizationRepository organizations;
    private final MongoTemplate mongo;

    /** Es Pro por su cuenta o porque actúa en nombre de una organización con plan de pago. */
    public boolean isPro(String userId, String organizationId) {
        if (organizationId != null && orgPlan(organizationId) != OrgPlan.FREE) {
            return true;
        }
        return users.findById(userId).map(u -> u.getPlan() == UserPlan.PRO).orElse(false);
    }

    public void requirePro(String userId, String organizationId, String feature) {
        if (!isPro(userId, organizationId)) {
            throw limit(feature + " está disponible en el plan Pro");
        }
    }

    /** Una oportunidad que ya tiene proyecto no se cuenta dos veces. */
    public void requireRoomForProject(String userId, String organizationId) {
        if (isPro(userId, organizationId)) {
            return;
        }
        long opportunities = mongo.count(Query.query(Criteria.where("publisherId").is(userId)
                .and("status").is(OpportunityStatus.OPEN).and("projectId").exists(false)), Opportunity.class);
        long projects = mongo.count(Query.query(Criteria.where("ownerId").is(userId)
                .and("status").is(ProjectStatus.ACTIVE)), Project.class);
        if (opportunities + projects >= FREE_ACTIVE_LIMIT) {
            throw limit("El plan Free permite " + FREE_ACTIVE_LIMIT + " oportunidades o proyectos activos");
        }
    }

    public void requireRoomForMember(String organizationId) {
        if (orgPlan(organizationId) == OrgPlan.BUSINESS) {
            return;
        }
        long members = mongo.count(Query.query(Criteria.where("organizationId").is(organizationId)
                .and("status").in(MembershipStatus.ACTIVE, MembershipStatus.INVITED)), Membership.class);
        if (members >= FREE_MEMBER_LIMIT) {
            throw limit("Para superar " + FREE_MEMBER_LIMIT + " miembros la organización necesita el plan Business");
        }
    }

    public void requireBusiness(String organizationId) {
        if (orgPlan(organizationId) != OrgPlan.BUSINESS) {
            throw limit("Los roles personalizados están disponibles en el plan Business");
        }
    }

    private OrgPlan orgPlan(String organizationId) {
        return organizations.findById(organizationId).map(Organization::getPlan).orElse(OrgPlan.FREE);
    }

    private static ApiException limit(String message) {
        return ApiException.forbidden("PLAN_LIMIT", message);
    }
}
