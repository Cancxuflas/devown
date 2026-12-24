package com.devown.project;

import com.devown.common.security.CurrentUser;
import com.devown.project.dto.ProjectDtos.DeliverableDto;
import com.devown.project.dto.ProjectDtos.ReviewDeliverableRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/deliverables")
@RequiredArgsConstructor
@Tag(name = "Entregables")
public class DeliverableController {

    private final DeliverableService service;

    @GetMapping
    @Operation(summary = "Entregas del proyecto")
    public List<DeliverableDto> list(@PathVariable String projectId) {
        return service.list(CurrentUser.id(), projectId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Entregar trabajo, con archivo opcional (máx. 10 MB)")
    public DeliverableDto submit(@PathVariable String projectId, @RequestParam String title,
                                 @RequestParam(required = false) String note,
                                 @RequestParam(required = false) String taskId,
                                 @RequestPart(name = "file", required = false) MultipartFile file) {
        return service.submit(CurrentUser.id(), projectId, title, note, taskId, file);
    }

    @PostMapping("/{id}/review")
    @Operation(summary = "Aprobar o pedir cambios (permiso DELIVERABLES_REVIEW)")
    public DeliverableDto review(@PathVariable String projectId, @PathVariable String id,
                                 @Valid @RequestBody ReviewDeliverableRequest request) {
        return service.review(CurrentUser.id(), projectId, id, request);
    }

    @GetMapping("/{id}/file")
    @Operation(summary = "Descargar el archivo de una entrega")
    public ResponseEntity<Resource> download(@PathVariable String projectId, @PathVariable String id) {
        return service.download(CurrentUser.id(), projectId, id);
    }
}
