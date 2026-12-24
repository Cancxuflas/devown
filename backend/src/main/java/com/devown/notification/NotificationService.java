package com.devown.notification;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.notification.dto.NotificationDto;
import com.devown.notification.model.Notification;
import com.devown.notification.model.NotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final MongoTemplate mongo;
    private final SimpMessagingTemplate broker;

    /** Guarda el aviso y lo envía en tiempo real si el usuario está conectado. */
    public void send(String userId, NotificationType type, String text, String link) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setText(text);
        n.setLink(link);
        NotificationDto dto = NotificationDto.of(notifications.save(n));
        broker.convertAndSendToUser(userId, "/queue/notifications", dto);
    }

    public PageResponse<NotificationDto> list(String userId, PageParams params) {
        Page<Notification> page = notifications.findByUserId(userId,
                params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(page.getContent().stream().map(NotificationDto::of).toList(),
                params, page.getTotalElements());
    }

    public long unread(String userId) {
        return notifications.countByUserIdAndReadFalse(userId);
    }

    /** Con id null marca todos los avisos del usuario. */
    public void markRead(String userId, String id) {
        Criteria c = Criteria.where("userId").is(userId).and("read").is(false);
        if (id != null) {
            c = c.and("_id").is(id);
        }
        mongo.updateMulti(Query.query(c), new Update().set("read", true), Notification.class);
    }
}
