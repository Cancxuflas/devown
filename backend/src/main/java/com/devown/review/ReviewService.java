package com.devown.review;

import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.network.FollowRepository;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.opportunity.model.Application;
import com.devown.opportunity.model.ApplicationKind;
import com.devown.opportunity.model.ApplicationState;
import com.devown.opportunity.model.Opportunity;
import com.devown.opportunity.model.OpportunityStatus;
import com.devown.plan.PlanService;
import com.devown.project.ProjectAccess;
import com.devown.project.model.Agreement;
import com.devown.project.model.AgreementStatus;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectMember;
import com.devown.project.model.ProjectStatus;
import com.devown.review.dto.ReviewDtos.CollaboratorDto;
import com.devown.review.dto.ReviewDtos.HistoryItemDto;
import com.devown.review.dto.ReviewDtos.MyStatsDto;
import com.devown.review.dto.ReviewDtos.ProfileStatsDto;
import com.devown.review.dto.ReviewDtos.ReviewDto;
import com.devown.review.dto.ReviewDtos.ReviewRequest;
import com.devown.review.model.Review;
import com.devown.user.UserDirectory;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviews;
    private final ProjectAccess access;
    private final UserService users;
    private final UserDirectory directory;
    private final FollowRepository follows;
    private final PlanService plans;
    private final NotificationService notifications;
    private final MongoTemplate mongo;

    /** Solo entre miembros activos de un proyecto finalizado, y una vez por persona. */
    public ReviewDto create(String me, String projectId, ReviewRequest req) {
        Project p = access.requireActive(projectId, me).project();
        if (p.getStatus() != ProjectStatus.FINISHED) {
            throw ApiException.conflict("PROJECT_NOT_FINISHED", "Solo se pueden valorar colaboraciones finalizadas");
        }
        List<String> team = p.activeMemberIds();
        if (me.equals(req.recipientId()) || !team.contains(me) || !team.contains(req.recipientId())) {
            throw ApiException.forbidden("NOT_A_COLLABORATOR", "Solo puedes valorar a quienes colaboraron contigo");
        }
        Review r = new Review();
        r.setProjectId(projectId);
        r.setAuthorId(me);
        r.setRecipientId(req.recipientId());
        r.setScore(req.score());
        r.setComment(req.comment() == null || req.comment().isBlank() ? null : req.comment().trim());
        try {
            r = reviews.save(r);
        } catch (DuplicateKeyException e) {
            throw ApiException.conflict("ALREADY_REVIEWED", "Ya has valorado a esta persona en este proyecto");
        }
        notifications.send(req.recipientId(), NotificationType.REVIEW,
                directory.one(me).displayName() + " te ha valorado en " + p.getName(), "/perfil/" + req.recipientId());
        return toDtos(List.of(r)).get(0);
    }

    public List<ReviewDto> ofProject(String me, String projectId) {
        access.requireActive(projectId, me);
        return toDtos(reviews.findByProjectId(projectId));
    }

    public PageResponse<ReviewDto> ofUser(String me, String userId, PageParams params) {
        users.requireVisible(userId, me);
        Page<Review> page = reviews.findByRecipientId(userId, params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(toDtos(page.getContent()), params, page.getTotalElements());
    }

    /** Proyectos finalizados dentro de Devown, con la nota media recibida en cada uno. */
    public PageResponse<HistoryItemDto> history(String me, String userId, PageParams params) {
        users.requireVisible(userId, me);
        Query query = Query.query(finishedWith(userId));
        long total = mongo.count(query, Project.class);
        List<Project> list = mongo.find(query.with(params.toPageable(Sort.by(Sort.Direction.DESC, "finishedAt"))), Project.class);
        Map<String, Double> scores = reviews.findByRecipientIdAndProjectIdIn(userId, list.stream().map(Project::getId).toList())
                .stream().collect(Collectors.groupingBy(Review::getProjectId, Collectors.averagingInt(Review::getScore)));
        return PageResponse.of(list.stream().map(p -> new HistoryItemDto(p.getName(),
                p.member(userId).map(ProjectMember::getTitle).orElse(null), p.getFinishedAt(),
                scores.get(p.getId()))).toList(), params, total);
    }

    public ProfileStatsDto stats(String me, String userId) {
        users.requireVisible(userId, me);
        return profileStats(userId);
    }

    /** Personas con las que ya he terminado algún proyecto, para volver a contar con ellas. */
    public List<CollaboratorDto> collaborators(String me) {
        List<Project> finished = mongo.find(Query.query(finishedWith(me))
                .with(Sort.by(Sort.Direction.DESC, "finishedAt")).limit(200), Project.class);
        Map<String, List<Project>> byPerson = new java.util.LinkedHashMap<>();
        for (Project p : finished) {
            for (String id : p.activeMemberIds()) {
                if (!id.equals(me)) {
                    byPerson.computeIfAbsent(id, k -> new ArrayList<>()).add(p);
                }
            }
        }
        Map<String, PersonDto> people = directory.byIds(byPerson.keySet());
        return byPerson.entrySet().stream().filter(e -> people.containsKey(e.getKey()))
                .map(e -> new CollaboratorDto(people.get(e.getKey()), e.getValue().size(), e.getValue().get(0).getName()))
                .toList();
    }

    public MyStatsDto myStats(String me) {
        plans.requirePro(me, null, "El panel de estadísticas");
        long activeProjects = mongo.count(Query.query(Criteria.where("status").is(ProjectStatus.ACTIVE)
                .and("members").elemMatch(Criteria.where("userId").is(me).and("status").is(MemberStatus.ACTIVE))), Project.class);
        long open = mongo.count(Query.query(Criteria.where("publisherId").is(me)
                .and("status").is(OpportunityStatus.OPEN)), Opportunity.class);
        Criteria sent = Criteria.where("userId").is(me).and("kind").is(ApplicationKind.REQUEST);
        long total = mongo.count(Query.query(sent), Application.class);
        long accepted = mongo.count(Query.query(Criteria.where("userId").is(me).and("kind").is(ApplicationKind.REQUEST)
                .and("state").in(ApplicationState.ACCEPTED, ApplicationState.ENDED)), Application.class);
        long agreed = mongo.find(Query.query(Criteria.where("userId").is(me)
                        .and("status").is(AgreementStatus.ACCEPTED)), Agreement.class)
                .stream().mapToLong(Agreement::getAmountCents).sum();
        return new MyStatsDto(profileStats(me), activeProjects, open, total, accepted, agreed);
    }

    private ProfileStatsDto profileStats(String userId) {
        var result = mongo.aggregate(Aggregation.newAggregation(
                Aggregation.match(Criteria.where("recipientId").is(userId)),
                Aggregation.group().avg("score").as("rating").count().as("total")), Review.class, org.bson.Document.class)
                .getUniqueMappedResult();
        return new ProfileStatsDto(follows.countByFollowedId(userId), follows.countByFollowerId(userId),
                mongo.count(Query.query(finishedWith(userId)), Project.class),
                result == null ? null : result.getDouble("rating"),
                result == null ? 0 : ((Number) result.get("total")).longValue());
    }

    private static Criteria finishedWith(String userId) {
        return Criteria.where("status").is(ProjectStatus.FINISHED)
                .and("members").elemMatch(Criteria.where("userId").is(userId).and("status").is(MemberStatus.ACTIVE));
    }

    private List<ReviewDto> toDtos(List<Review> list) {
        Map<String, PersonDto> people = directory.byIds(
                list.stream().flatMap(r -> Stream.of(r.getAuthorId(), r.getRecipientId())).toList());
        return list.stream().map(r -> new ReviewDto(r.getId(),
                people.getOrDefault(r.getAuthorId(), UserDirectory.unknown(r.getAuthorId())),
                people.getOrDefault(r.getRecipientId(), UserDirectory.unknown(r.getRecipientId())),
                r.getScore(), r.getComment(), r.getCreatedAt())).toList();
    }
}
