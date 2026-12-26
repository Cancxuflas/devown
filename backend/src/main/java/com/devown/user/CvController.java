package com.devown.user;

import com.devown.common.security.CurrentUser;
import com.devown.file.FileService;
import com.devown.user.dto.MeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Usuarios y perfiles")
public class CvController {

    private final UserService users;
    private final FileService files;

    @PutMapping(value = "/me/cv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir o sustituir mi currículum (PDF, máx. 4 MB)")
    public MeResponse upload(@RequestPart("file") MultipartFile file) {
        String userId = CurrentUser.id();
        return users.replaceCv(userId, files.storeCv(userId, file).getId());
    }

    @DeleteMapping("/me/cv")
    @Operation(summary = "Eliminar mi currículum")
    public MeResponse delete() {
        return users.replaceCv(CurrentUser.id(), null);
    }

    @GetMapping("/{id}/cv")
    @Operation(summary = "Descargar un currículum (según su visibilidad)")
    public ResponseEntity<Resource> download(@PathVariable String id) {
        return files.download(users.visibleCvFileId(id, CurrentUser.id()));
    }
}
