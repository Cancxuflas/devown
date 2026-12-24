package com.devown.project.event;

/** Un miembro ha salido del equipo o ha rechazado las condiciones iniciales. */
public record MemberLeftEvent(String projectId, String opportunityId, String userId) {
}
