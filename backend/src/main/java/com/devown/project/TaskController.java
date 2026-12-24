package com.devown.project;

import com.devown.common.security.CurrentUser;
import com.devown.project.dto.ProjectDtos.TaskDto;
import com.devown.project.dto.ProjectDtos.TaskRequest;
import com.devown.project.dto.ProjectDtos.TaskStateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/tasks")
@RequiredArgsConstructor
@Tag(name = "Tareas")
public class TaskController {

    private final TaskService service;

    @GetMapping
    @Operation(summary = "Tablero de tareas")
    public List<TaskDto> list(@PathVariable String projectId) {
        return service.list(CurrentUser.id(), projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una tarea (permiso TASKS_MANAGE)")
    public TaskDto create(@PathVariable String projectId, @Valid @RequestBody TaskRequest request) {
        return service.create(CurrentUser.id(), projectId, request);
    }

    @PutMapping("/{taskId}")
    @Operation(summary = "Editar una tarea (permiso TASKS_MANAGE)")
    public TaskDto update(@PathVariable String projectId, @PathVariable String taskId,
                          @Valid @RequestBody TaskRequest request) {
        return service.update(CurrentUser.id(), projectId, taskId, request);
    }

    @PatchMapping("/{taskId}/state")
    @Operation(summary = "Mover una tarea (persona asignada o permiso TASKS_MANAGE)")
    public TaskDto move(@PathVariable String projectId, @PathVariable String taskId,
                        @Valid @RequestBody TaskStateRequest request) {
        return service.move(CurrentUser.id(), projectId, taskId, request.state());
    }

    @DeleteMapping("/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar una tarea (permiso TASKS_MANAGE)")
    public void delete(@PathVariable String projectId, @PathVariable String taskId) {
        service.delete(CurrentUser.id(), projectId, taskId);
    }
}
