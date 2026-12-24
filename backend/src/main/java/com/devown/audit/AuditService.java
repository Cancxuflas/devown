package com.devown.audit;

import com.devown.audit.dto.AuditLogDto;
import com.devown.audit.model.AuditLog;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.user.UserDirectory;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository logs;
    private final UserDirectory directory;

    public void log(String actorId, String action, String targetId, String detail) {
        save(actorId, action, targetId, null, detail);
    }

    /** Actividad de un proyecto: la ven todos los miembros del equipo. */
    public void project(String projectId, String actorId, String action, String detail) {
        save(actorId, action, projectId, projectId, detail);
    }

    public PageResponse<AuditLogDto> list(String projectId, PageParams params) {
        Pageable pageable = params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AuditLog> page = projectId == null ? logs.findAll(pageable) : logs.findByProjectId(projectId, pageable);
        Map<String, PersonDto> people = directory.byIds(page.map(AuditLog::getActorId).getContent());
        return PageResponse.of(page.getContent().stream()
                .map(l -> new AuditLogDto(l.getId(),
                        people.getOrDefault(l.getActorId(), UserDirectory.unknown(l.getActorId())),
                        l.getAction(), l.getTargetId(), l.getDetail(), l.getCreatedAt()))
                .toList(), params, page.getTotalElements());
    }

    private void save(String actorId, String action, String targetId, String projectId, String detail) {
        AuditLog entry = new AuditLog();
        entry.setActorId(actorId);
        entry.setAction(action);
        entry.setTargetId(targetId);
        entry.setProjectId(projectId);
        entry.setDetail(detail);
        logs.save(entry);
    }
}
