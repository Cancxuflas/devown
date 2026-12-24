package com.devown.project;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.file.FileService;
import com.devown.file.model.StoredFile;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.project.ProjectAccess.Grant;
import com.devown.project.dto.ProjectDtos.DeliverableDto;
import com.devown.project.dto.ProjectDtos.ReviewDeliverableRequest;
import com.devown.project.model.Deliverable;
import com.devown.project.model.DeliverableState;
import com.devown.project.model.Project;
import com.devown.project.model.ProjectPermission;
import com.devown.user.UserDirectory;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DeliverableService {

    private final DeliverableRepository deliverables;
    private final TaskRepository tasks;
    private final ProjectAccess access;
    private final FileService files;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final AuditService audit;
    private final MongoTemplate mongo;

    public List<DeliverableDto> list(String me, String projectId) {
        access.requireActive(projectId, me);
        return toDtos(deliverables.findByProjectIdOrderByCreatedAtDesc(projectId));
    }

    public DeliverableDto submit(String me, String projectId, String title, String note, String taskId, MultipartFile file) {
        Project p = access.requireActive(projectId, me).project();
        ProjectAccess.requireOpen(p);
        if (title == null || title.isBlank() || title.length() > 160 || (note != null && note.length() > 2000)) {
            throw ApiException.badRequest("VALIDATION_ERROR", "Indica un título de hasta 160 caracteres");
        }
        String task = taskId == null || taskId.isBlank() ? null : taskId;
        if (task != null && tasks.findByIdAndProjectId(task, projectId).isEmpty()) {
            throw ApiException.badRequest("TASK_NOT_FOUND", "La tarea no pertenece a este proyecto");
        }
        Deliverable d = new Deliverable();
        d.setProjectId(projectId);
        d.setTaskId(task);
        d.setAuthorId(me);
        d.setTitle(title.trim());
        d.setNote(note == null || note.isBlank() ? null : note.trim());
        if (file != null && !file.isEmpty()) {
            d.setFileId(files.storeDeliverable(me, projectId, file).getId());
        }
        d = deliverables.save(d);
        audit.project(projectId, me, "DELIVERABLE_SUBMITTED", "Nueva entrega: " + d.getTitle());
        if (!p.getOwnerId().equals(me)) {
            notifications.send(p.getOwnerId(), NotificationType.PROJECT,
                    directory.one(me).displayName() + " ha entregado «" + d.getTitle() + "»", "/proyectos/" + projectId);
        }
        return toDtos(List.of(d)).get(0);
    }

    public DeliverableDto review(String me, String projectId, String id, ReviewDeliverableRequest req) {
        Grant g = access.require(projectId, me, ProjectPermission.DELIVERABLES_REVIEW);
        ProjectAccess.requireOpen(g.project());
        Deliverable d = getOrThrow(projectId, id);
        if (d.getAuthorId().equals(me) && !g.manager()) {
            throw ApiException.forbidden("SELF_REVIEW", "No puedes validar tu propia entrega");
        }
        var result = mongo.updateFirst(
                Query.query(Criteria.where("_id").is(id).and("state").is(DeliverableState.SUBMITTED)),
                new Update().set("state", req.approved() ? DeliverableState.APPROVED : DeliverableState.CHANGES_REQUESTED)
                        .set("reviewComment", req.comment()).set("reviewedBy", me), Deliverable.class);
        if (result.getMatchedCount() == 0) {
            throw ApiException.conflict("ALREADY_REVIEWED", "Esta entrega ya está revisada");
        }
        audit.project(projectId, me, "DELIVERABLE_REVIEWED",
                "«" + d.getTitle() + "»: " + (req.approved() ? "aprobada" : "con cambios pendientes"));
        if (!d.getAuthorId().equals(me)) {
            notifications.send(d.getAuthorId(), NotificationType.PROJECT, "Tu entrega «" + d.getTitle() + "» "
                    + (req.approved() ? "ha sido aprobada" : "necesita cambios"), "/proyectos/" + projectId);
        }
        return toDtos(List.of(getOrThrow(projectId, id))).get(0);
    }

    public ResponseEntity<Resource> download(String me, String projectId, String id) {
        access.requireActive(projectId, me);
        Deliverable d = getOrThrow(projectId, id);
        if (d.getFileId() == null) {
            throw ApiException.notFound("FILE_NOT_FOUND", "La entrega no tiene archivo");
        }
        return files.download(d.getFileId());
    }

    private Deliverable getOrThrow(String projectId, String id) {
        return deliverables.findByIdAndProjectId(id, projectId)
                .orElseThrow(() -> ApiException.notFound("DELIVERABLE_NOT_FOUND", "Entrega no encontrada"));
    }

    private List<DeliverableDto> toDtos(List<Deliverable> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream().map(Deliverable::getAuthorId).toList());
        Map<String, StoredFile> stored = files.byIds(list.stream().map(Deliverable::getFileId).toList());
        return list.stream().map(d -> {
            StoredFile f = d.getFileId() == null ? null : stored.get(d.getFileId());
            return new DeliverableDto(d.getId(), d.getTitle(), d.getNote(), d.getTaskId(),
                    people.getOrDefault(d.getAuthorId(), UserDirectory.unknown(d.getAuthorId())), d.getState(),
                    d.getReviewComment(), f == null ? null : f.getName(), f == null ? null : f.getSize(), d.getCreatedAt());
        }).toList();
    }
}
