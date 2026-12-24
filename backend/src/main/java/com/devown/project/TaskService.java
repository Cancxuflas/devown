package com.devown.project;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.project.ProjectAccess.Grant;
import com.devown.project.dto.ProjectDtos.TaskDto;
import com.devown.project.dto.ProjectDtos.TaskRequest;
import com.devown.project.model.ProjectPermission;
import com.devown.project.model.ProjectStatus;
import com.devown.project.model.Task;
import com.devown.project.model.TaskState;
import com.devown.user.UserDirectory;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository tasks;
    private final ProjectAccess access;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final AuditService audit;

    public List<TaskDto> list(String me, String projectId) {
        Grant g = access.requireActive(projectId, me);
        return toDtos(me, g, tasks.findByProjectIdOrderByCreatedAt(projectId));
    }

    public TaskDto create(String me, String projectId, TaskRequest req) {
        Grant g = requireManage(me, projectId);
        Task t = new Task();
        t.setProjectId(projectId);
        apply(me, g, t, req);
        t = tasks.save(t);
        audit.project(projectId, me, "TASK_CREATED", "Tarea creada: " + t.getTitle());
        return toDtos(me, g, List.of(t)).get(0);
    }

    public TaskDto update(String me, String projectId, String taskId, TaskRequest req) {
        Grant g = requireManage(me, projectId);
        Task t = getOrThrow(projectId, taskId);
        apply(me, g, t, req);
        return toDtos(me, g, List.of(tasks.save(t))).get(0);
    }

    /** Un colaborador solo puede mover las tareas que tiene asignadas. */
    public TaskDto move(String me, String projectId, String taskId, TaskState state) {
        Grant g = access.requireActive(projectId, me);
        ProjectAccess.requireOpen(g.project());
        Task t = getOrThrow(projectId, taskId);
        if (!canMove(me, g, t)) {
            throw ApiException.forbidden("NOT_ASSIGNED", "Solo puedes mover las tareas que tienes asignadas");
        }
        if (t.getState() != state) {
            t.setState(state);
            t = tasks.save(t);
            audit.project(projectId, me, "TASK_MOVED", "«" + t.getTitle() + "» pasa a " + switch (state) {
                case TODO -> "Pendiente";
                case IN_PROGRESS -> "En curso";
                case DONE -> "Completada";
            });
        }
        return toDtos(me, g, List.of(t)).get(0);
    }

    public void delete(String me, String projectId, String taskId) {
        requireManage(me, projectId);
        Task t = getOrThrow(projectId, taskId);
        tasks.delete(t);
        audit.project(projectId, me, "TASK_DELETED", "Tarea eliminada: " + t.getTitle());
    }

    private Grant requireManage(String me, String projectId) {
        Grant g = access.require(projectId, me, ProjectPermission.TASKS_MANAGE);
        ProjectAccess.requireOpen(g.project());
        return g;
    }

    private void apply(String me, Grant g, Task t, TaskRequest req) {
        String assignee = req.assigneeId() == null || req.assigneeId().isBlank() ? null : req.assigneeId();
        if (assignee != null && !g.project().activeMemberIds().contains(assignee)) {
            throw ApiException.badRequest("ASSIGNEE_NOT_MEMBER", "La persona asignada debe ser miembro activo del proyecto");
        }
        boolean newAssignee = assignee != null && !assignee.equals(t.getAssigneeId()) && !assignee.equals(me);
        t.setTitle(req.title().trim());
        t.setDescription(req.description() == null ? null : req.description().trim());
        t.setAssigneeId(assignee);
        t.setDueDate(req.dueDate());
        if (newAssignee) {
            notifications.send(assignee, NotificationType.PROJECT,
                    "Te han asignado «" + t.getTitle() + "» en " + g.project().getName(), "/proyectos/" + g.project().getId());
        }
    }

    private Task getOrThrow(String projectId, String taskId) {
        return tasks.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> ApiException.notFound("TASK_NOT_FOUND", "Tarea no encontrada"));
    }

    private static boolean canMove(String me, Grant g, Task t) {
        return g.project().getStatus() == ProjectStatus.ACTIVE
                && (g.has(ProjectPermission.TASKS_MANAGE) || me.equals(t.getAssigneeId()));
    }

    private List<TaskDto> toDtos(String me, Grant g, List<Task> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream().map(Task::getAssigneeId).toList());
        return list.stream().map(t -> new TaskDto(t.getId(), t.getTitle(), t.getDescription(),
                t.getAssigneeId() == null ? null
                        : people.getOrDefault(t.getAssigneeId(), UserDirectory.unknown(t.getAssigneeId())),
                t.getState(), t.getDueDate(), canMove(me, g, t))).toList();
    }
}
