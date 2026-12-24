package com.devown.account;

import com.devown.audit.AuditService;
import com.devown.audit.model.AuditLog;
import com.devown.auth.model.AuthToken;
import com.devown.chat.model.Conversation;
import com.devown.chat.model.Message;
import com.devown.common.exception.ApiException;
import com.devown.file.FileService;
import com.devown.network.model.Block;
import com.devown.network.model.Contact;
import com.devown.network.model.Follow;
import com.devown.notification.NotificationService;
import com.devown.notification.model.Notification;
import com.devown.notification.model.NotificationType;
import com.devown.opportunity.model.Application;
import com.devown.opportunity.model.ApplicationState;
import com.devown.opportunity.model.Opportunity;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.organization.model.Membership;
import com.devown.organization.model.MembershipStatus;
import com.devown.organization.model.OrgStatus;
import com.devown.organization.model.Organization;
import com.devown.organization.model.Role;
import com.devown.organization.model.SystemRoles;
import com.devown.post.model.Comment;
import com.devown.post.model.ModerationStatus;
import com.devown.post.model.Post;
import com.devown.project.ProjectService;
import com.devown.project.model.Agreement;
import com.devown.project.model.Deliverable;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectRole;
import com.devown.project.model.ProjectStatus;
import com.devown.project.model.Task;
import com.devown.review.model.Review;
import com.devown.user.UserService;
import com.devown.user.model.PlatformRole;
import com.devown.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Borra una cuenta y sus datos. Lo que forma parte del trabajo de otros (mensajes que recibieron, proyectos terminados,
 * acuerdos, entregas y valoraciones que escribió) se conserva sin su nombre: al no existir el usuario, la API muestra
 * «Usuario no disponible».
 *
 * <p>MongoDB sin réplica no tiene transacciones, así que el usuario se borra al final y cada paso se puede repetir:
 * si algo falla a medias, basta con volver a pedirlo.
 */
@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private static final String WORD = "ELIMINAR";

    private final UserService users;
    private final ProjectService projects;
    private final FileService files;
    private final NotificationService notifications;
    private final AuditService audit;
    private final PasswordEncoder encoder;
    private final MongoTemplate mongo;

    public void delete(String me, String confirmation) {
        User user = users.getOrThrow(me);
        confirm(user, confirmation);
        if (user.getRole() == PlatformRole.ADMIN) {
            throw ApiException.conflict("ADMIN_PROTECTED", "Una cuenta de administración no se puede borrar desde aquí");
        }
        List<Project> active = find(where("status").is(ProjectStatus.ACTIVE).and("members")
                .elemMatch(where("userId").is(me).and("status").ne(MemberStatus.REMOVED)), Project.class);
        List<Organization> owned = find(where("ownerId").is(me).and("status").is(OrgStatus.ACTIVE), Organization.class);
        Map<Organization, Membership> successors = successors(me, owned);
        requireNothingPending(me, active, successors);

        active.forEach(p -> leaveProject(me, p));
        successors.forEach((org, next) -> leaveOrganization(me, org, next));
        remove(where("userId").is(me), Membership.class);
        deleteOpportunities(me);
        deletePosts(me);
        forgetName(me, user.getDisplayName());

        remove(new Criteria().orOperator(where("userA").is(me), where("userB").is(me)), Contact.class);
        remove(new Criteria().orOperator(where("followerId").is(me), where("followedId").is(me)), Follow.class);
        remove(new Criteria().orOperator(where("blockerId").is(me), where("blockedId").is(me)), Block.class);
        remove(where("recipientId").is(me), Review.class);
        remove(where("userId").is(me), Notification.class);
        for (String file : new String[]{user.getCvFileId(), user.getAvatarFileId()}) {
            if (file != null) {
                files.delete(file);
            }
        }
        remove(where("userId").is(me), AuthToken.class);
        remove(where("_id").is(me), User.class);
        audit.log(me, "ACCOUNT_DELETED", me, "Cuenta borrada por su titular");
    }

    private void confirm(User user, String confirmation) {
        boolean ok = user.getPasswordHash() == null
                ? WORD.equalsIgnoreCase(confirmation.trim())
                : encoder.matches(confirmation, user.getPasswordHash());
        if (!ok) {
            throw ApiException.badRequest("WRONG_CONFIRMATION", user.getPasswordHash() == null
                    ? "Escribe " + WORD + " para confirmar" : "La contraseña no es correcta");
        }
    }

    // ---------------------------------------------------------------- comprobaciones

    /** Quién se queda cada organización: un administrador, o null si no queda nadie más o no hay ninguno. */
    private Map<Organization, Membership> successors(String me, List<Organization> owned) {
        Map<Organization, Membership> result = new LinkedHashMap<>();
        for (Organization org : owned) {
            Role admin = systemRole(org, SystemRoles.ADMIN);
            result.put(org, others(me, org).stream()
                    .filter(m -> admin != null && admin.getId().equals(m.getRoleId())).findFirst().orElse(null));
        }
        return result;
    }

    /** No se deja a un equipo sin responsable: antes tiene que resolverlo. */
    private void requireNothingPending(String me, List<Project> active, Map<Organization, Membership> successors) {
        List<String> pending = new ArrayList<>();
        active.stream().filter(p -> isLead(me, p) && hasTeam(me, p))
                .forEach(p -> pending.add("finaliza el proyecto «" + p.getName() + "»"));
        successors.forEach((org, next) -> {
            if (next == null && !others(me, org).isEmpty()) {
                pending.add("nombra a alguien ADMIN en «" + org.getName() + "»");
            }
        });
        if (!pending.isEmpty()) {
            throw ApiException.conflict("PENDING_RESPONSIBILITIES",
                    "Hay personas que dependen de ti. Antes de borrar la cuenta: " + String.join("; ", pending));
        }
    }

    private static boolean isLead(String me, Project p) {
        return p.member(me).filter(m -> m.getRole() == ProjectRole.LEAD).isPresent();
    }

    private static boolean hasTeam(String me, Project p) {
        return p.getMembers().stream().anyMatch(m -> !m.getUserId().equals(me) && m.getStatus() != MemberStatus.REMOVED);
    }

    private List<Membership> others(String me, Organization org) {
        return find(where("organizationId").is(org.getId()).and("status").is(MembershipStatus.ACTIVE).and("userId").ne(me),
                Membership.class);
    }

    private Role systemRole(Organization org, String name) {
        return find(where("organizationId").is(org.getId()).and("name").is(name).and("system").is(true), Role.class)
                .stream().findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- pasos

    private void leaveProject(String me, Project p) {
        if (!isLead(me, p)) {
            projects.removeMember(me, p.getId(), me); // libera la plaza y las tareas, y actualiza el chat
        } else if (p.getOrganizationId() == null && p.getMembers().size() == 1) {
            deleteProject(p.getId());
        } else {
            // Alguien participó, o es de una organización: queda como historial.
            mongo.updateFirst(Query.query(where("_id").is(p.getId())), new Update()
                    .set("status", ProjectStatus.FINISHED).set("finishedAt", Instant.now()), Project.class);
        }
    }

    private void deleteProject(String id) {
        find(where("projectId").is(id), Deliverable.class).stream().map(Deliverable::getFileId)
                .filter(java.util.Objects::nonNull).forEach(files::delete);
        find(where("projectId").is(id), Conversation.class)
                .forEach(c -> remove(where("conversationId").is(c.getId()), Message.class));
        for (Class<?> type : List.of(Deliverable.class, Task.class, Agreement.class, Conversation.class, AuditLog.class)) {
            remove(where("projectId").is(id), type);
        }
        remove(where("_id").is(id), Project.class);
    }

    private void leaveOrganization(String me, Organization org, Membership next) {
        if (next != null) {
            mongo.updateFirst(Query.query(where("_id").is(next.getId())),
                    new Update().set("roleId", systemRole(org, SystemRoles.OWNER).getId()), Membership.class);
            mongo.updateFirst(Query.query(where("_id").is(org.getId())),
                    new Update().set("ownerId", next.getUserId()), Organization.class);
            audit.log(me, "ORGANIZATION_TRANSFERRED", org.getId(), "La propiedad pasa a un administrador");
            notifications.send(next.getUserId(), NotificationType.ORGANIZATION,
                    "Ahora la organización " + org.getName() + " es tuya: su propietario ha borrado su cuenta", "/organizaciones");
            return;
        }
        withdraw(where("organizationId").is(org.getId()));
        remove(where("organizationId").is(org.getId()), Membership.class);
        mongo.updateFirst(Query.query(where("_id").is(org.getId())),
                new Update().set("status", OrgStatus.ARCHIVED), Organization.class);
    }

    private void deleteOpportunities(String me) {
        withdraw(where("publisherId").is(me).and("organizationId").exists(false));
        // Las solicitudes aceptadas explican quién ocupó una plaza: se conservan sin su texto.
        remove(where("userId").is(me).and("state").nin(ApplicationState.ACCEPTED, ApplicationState.ENDED), Application.class);
        mongo.updateMulti(Query.query(where("userId").is(me)),
                new Update().set("message", "").unset("portfolioUrl"), Application.class);
    }

    /** Retira oportunidades y avisa a quien esperaba respuesta. */
    private void withdraw(Criteria criteria) {
        for (Opportunity o : find(criteria, Opportunity.class)) {
            for (Application a : find(where("opportunityId").is(o.getId()).and("state").is(ApplicationState.PENDING), Application.class)) {
                mongo.updateFirst(Query.query(where("_id").is(a.getId())),
                        new Update().set("state", ApplicationState.REJECTED).unset("activeKey"), Application.class);
                notifications.send(a.getUserId(), NotificationType.APPLICATION, "Se ha retirado la oportunidad " + o.getTitle(), "/solicitudes");
            }
            mongo.updateFirst(Query.query(where("_id").is(o.getId())),
                    new Update().set("status", OpportunityStatus.REMOVED), Opportunity.class);
        }
    }

    private void deletePosts(String me) {
        List<String> posts = find(where("authorId").is(me), Post.class).stream().map(Post::getId).toList();
        remove(where("postId").in(posts), Comment.class);
        remove(where("_id").in(posts), Post.class);
        for (Comment c : find(where("authorId").is(me), Comment.class)) {
            remove(where("_id").is(c.getId()), Comment.class);
            if (c.getStatus() == ModerationStatus.VISIBLE) {
                mongo.updateFirst(Query.query(where("_id").is(c.getPostId())), new Update().inc("commentCount", -1), Post.class);
            }
        }
        mongo.updateMulti(Query.query(where("likedBy").is(me)), new Update().pull("likedBy", me), Post.class);
    }

    /** La actividad de los proyectos menciona a la gente por su nombre. */
    private void forgetName(String me, String name) {
        List<String> ids = find(where("members.userId").is(me), Project.class).stream().map(Project::getId).toList();
        for (String text : List.of("Se incorpora %s", "%s ya no está en el equipo", "Permisos o función actualizados: %s")) {
            mongo.updateMulti(Query.query(where("projectId").in(ids).and("detail").is(text.formatted(name))),
                    new Update().set("detail", text.formatted("Usuario no disponible")), AuditLog.class);
        }
    }

    // ---------------------------------------------------------------- utilidades

    private static Criteria where(String field) {
        return Criteria.where(field);
    }

    private <T> List<T> find(Criteria criteria, Class<T> type) {
        return mongo.find(Query.query(criteria), type);
    }

    private void remove(Criteria criteria, Class<?> type) {
        mongo.remove(Query.query(criteria), type);
    }
}
