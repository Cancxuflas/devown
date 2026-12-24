package com.devown.account;

import com.devown.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
@Tag(name = "Mi cuenta")
public class AccountController {

    private final DataExportService exports;
    private final AccountDeletionService deletion;

    @GetMapping("/export")
    @Operation(summary = "Descargar mis datos (ZIP)")
    public ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "application/zip")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("mis-datos-devown.zip").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(exports.export(CurrentUser.id()));
    }

    /** POST y no DELETE porque la confirmación va en el cuerpo. */
    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar mi cuenta. No se puede deshacer")
    public void delete(@Valid @RequestBody DeleteAccountRequest request) {
        deletion.delete(CurrentUser.id(), request.confirmation());
    }
}
