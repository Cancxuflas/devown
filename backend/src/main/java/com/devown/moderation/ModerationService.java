package com.devown.moderation;

import com.devown.audit.AuditService;
import com.devown.auth.AuthTokenService;
import com.devown.chat.ChatService;
import com.devown.chat.MessageRepository;
import com.devown.chat.model.Message;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.moderation.dto.ModerationDtos.AdminUserDto;
import com.devown.moderation.dto.ModerationDtos.ReportDto;
import com.devown.moderation.dto.ModerationDtos.ReportRequest;
import com.devown.moderation.dto.ModerationDtos.ResolveReportRequest;
import com.devown.moderation.model.Report;
import com.devown.moderation.model.ReportStatus;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.opportunity.OpportunityService;
import com.devown.opportunity.model.Opportunity;
import com.devown.post.CommentRepository;
import com.devown.post.PostService;
import com.devown.post.model.Comment;
import com.devown.post.model.Post;
import com.devown.user.UserDirectory;
import com.devown.user.UserRepository;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import com.devown.user.model.PlatformRole;
import com.devown.user.model.User;
import com.devown.user.model.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ModerationService {

    private final ReportRepository reports;
    private final PostService posts;
    private final CommentRepository comments;
    private final MessageRepository messages;
    private final ChatService chat;
    private final OpportunityService opportunities;
    private final UserService users;
    private final UserRepository userRepository;
    private final AuthTokenService tokens;
    private final UserDirectory directory;
    private final AuditService audit;
    private final NotificationService notifications;
    private final MongoTemplate mongo;

    private record Target(String ownerId, String excerpt) {
    }

    /** Solo se puede denunciar lo que el usuario puede ver. */
    public void report(String me, ReportRequest req) {
        Target target = switch (req.targetType()) {
            case USER -> new Target(req.targetId(), users.requireActive(req.targetId()).getDisplayName());
            case POST -> {
                Post p = posts.requireVisible(me, req.targetId());
                yield new Target(p.getAuthorId(), p.getContent());
            }
            case COMMENT -> {
                Comment c = comments.findById(req.targetId()).orElseThrow(ModerationService::notFound);
                posts.requireVisible(me, c.getPostId());
                yield new Target(c.getAuthorId(), c.getContent());
            }
            case MESSAGE -> {
                Message m = messages.findById(req.targetId()).orElseThrow(ModerationService::notFound);
                chat.requireParticipant(me, m.getConversationId());
                yield new Target(m.getSenderId(), m.getContent());
            }
            case OPPORTUNITY -> {
                Opportunity o = opportunities.requireVisible(me, req.targetId());
                yield new Target(o.getPublisherId(), o.getTitle());
            }
        };
        if (target.ownerId().equals(me)) {
            throw ApiException.badRequest("SELF_ACTION", "No puedes denunciarte a ti mismo");
        }
        if (reports.existsByReporterIdAndTargetIdAndStatus(me, req.targetId(), ReportStatus.OPEN)) {
            throw ApiException.conflict("ALREADY_REPORTED", "Ya has denunciado este contenido");
        }
        Report r = new Report();
        r.setReporterId(me);
        r.setTargetType(req.targetType());
        r.setTargetId(req.targetId());
        r.setTargetOwnerId(target.ownerId());
        r.setExcerpt(target.excerpt());
        r.setReason(req.reason().trim());
        reports.save(r);
    }

    // ---------------------------------------------------------------- administración

    public PageResponse<ReportDto> list(ReportStatus status, PageParams params) {
        Page<Report> page = reports.findByStatus(status, params.toPageable(Sort.by("createdAt")));
        Map<String, PersonDto> people = directory.byIds(page.getContent().stream()
                .flatMap(r -> Stream.of(r.getReporterId(), r.getTargetOwnerId())).toList());
        return PageResponse.of(page.getContent().stream().map(r -> new ReportDto(r.getId(),
                people.getOrDefault(r.getReporterId(), UserDirectory.unknown(r.getReporterId())), r.getTargetType(),
                people.getOrDefault(r.getTargetOwnerId(), UserDirectory.unknown(r.getTargetOwnerId())),
                r.getExcerpt(), r.getReason(), r.getStatus(), r.getResolution(), r.getCreatedAt())).toList(),
                params, page.getTotalElements());
    }

    /** Sin ninguna medida, la denuncia queda desestimada. */
    public void resolve(String admin, String id, ResolveReportRequest req) {
        Report r = reports.findById(id).filter(x -> x.getStatus() == ReportStatus.OPEN).orElseThrow(ModerationService::notFound);
        if (req.suspendUser()) {
            changeStatus(admin, r.getTargetOwnerId(), UserStatus.SUSPENDED);
        }
        if (req.removeContent()) {
            switch (r.getTargetType()) {
                case POST -> posts.moderatePost(r.getTargetId());
                case COMMENT -> posts.moderateComment(r.getTargetId());
                case MESSAGE -> chat.moderate(r.getTargetId());
                case OPPORTUNITY -> opportunities.moderate(r.getTargetId());
                case USER -> throw ApiException.badRequest("NO_CONTENT", "Una denuncia de usuario no tiene contenido que retirar");
            }
            notifications.send(r.getTargetOwnerId(), NotificationType.MODERATION,
                    "Hemos retirado un contenido tuyo por incumplir las normas", "/inicio");
        }
        boolean acted = req.removeContent() || req.suspendUser();
        r.setStatus(acted ? ReportStatus.RESOLVED : ReportStatus.DISMISSED);
        r.setResolution(req.note());
        r.setResolvedBy(admin);
        reports.save(r);
        audit.log(admin, acted ? "REPORT_RESOLVED" : "REPORT_DISMISSED", id, "Denuncia revisada");
    }

    public PageResponse<AdminUserDto> users(String q, PageParams params) {
        Query query = new Query();
        if (q != null && !q.isBlank()) {
            String regex = java.util.regex.Pattern.quote(q.trim());
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("displayName").regex(regex, "i"), Criteria.where("email").regex(regex, "i")));
        }
        long total = mongo.count(query, User.class);
        return PageResponse.of(mongo.find(query.with(params.toPageable(Sort.by("displayName"))), User.class).stream()
                .map(u -> new AdminUserDto(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(), u.getStatus(),
                        u.getCreatedAt())).toList(), params, total);
    }

    /** Suspender cierra las sesiones: el token se rechaza desde la siguiente petición. */
    public void changeStatus(String admin, String userId, UserStatus status) {
        if (status == UserStatus.DELETED) {
            throw ApiException.badRequest("INVALID_STATUS", "Solo se puede suspender o reactivar una cuenta");
        }
        User u = users.getOrThrow(userId);
        if (u.getRole() == PlatformRole.ADMIN) {
            throw ApiException.forbidden("ADMIN_PROTECTED", "No se puede suspender a un administrador");
        }
        u.setStatus(status);
        userRepository.save(u);
        if (status == UserStatus.SUSPENDED) {
            tokens.revokeAllRefresh(userId);
        }
        audit.log(admin, "USER_" + status, userId, "Estado de la cuenta actualizado");
    }

    private static ApiException notFound() {
        return ApiException.notFound("REPORT_TARGET_NOT_FOUND", "No se ha encontrado el contenido o la denuncia");
    }
}
