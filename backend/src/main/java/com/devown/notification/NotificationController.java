package com.devown.notification;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.notification.dto.NotificationDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Avisos")
public class NotificationController {

    private final NotificationService service;

    @GetMapping
    @Operation(summary = "Mis avisos (paginado)")
    public PageResponse<NotificationDto> list(@RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        return service.list(CurrentUser.id(), PageParams.of(page, size));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Número de avisos sin leer")
    public Map<String, Long> unread() {
        return Map.of("count", service.unread(CurrentUser.id()));
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marcar todos como leídos")
    public void readAll() {
        service.markRead(CurrentUser.id(), null);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Marcar un aviso como leído")
    public void read(@PathVariable String id) {
        service.markRead(CurrentUser.id(), id);
    }
}
