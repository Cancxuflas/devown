package com.devown.notification.dto;

import com.devown.notification.model.Notification;
import com.devown.notification.model.NotificationType;

import java.time.Instant;

public record NotificationDto(String id, NotificationType type, String text, String link, boolean read, Instant createdAt) {

    public static NotificationDto of(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getText(), n.getLink(), n.isRead(), n.getCreatedAt());
    }
}
