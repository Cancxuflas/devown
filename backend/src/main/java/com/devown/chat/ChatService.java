package com.devown.chat;

import com.devown.chat.dto.ChatDtos.ConversationDto;
import com.devown.chat.dto.ChatDtos.MessageDto;
import com.devown.chat.dto.ChatDtos.StartConversationRequest;
import com.devown.chat.model.Conversation;
import com.devown.chat.model.ConversationStatus;
import com.devown.chat.model.ConversationType;
import com.devown.chat.model.Message;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.post.model.ModerationStatus;
import com.devown.project.event.TeamChangedEvent;
import com.devown.project.model.MemberStatus;
import com.devown.project.model.Project;
import com.devown.user.ContactChecker;
import com.devown.user.UserDirectory;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int MAX_LENGTH = 2000;

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final ContactChecker contacts;
    private final UserService users;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final SimpMessagingTemplate broker;
    private final MongoTemplate mongo;

    /**
     * Escribe a una persona. Entre contactos o compañeros de proyecto la conversación se abre directamente;
     * en otro caso queda como solicitud de mensaje.
     */
    public ConversationDto start(String me, StartConversationRequest req) {
        String other = req.userId();
        if (me.equals(other)) {
            throw ApiException.badRequest("SELF_ACTION", "No puedes escribirte a ti mismo");
        }
        users.requireActive(other);
        if (contacts.isBlocked(me, other)) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado");
        }
        String key = me.compareTo(other) < 0 ? me + ":" + other : other + ":" + me;
        Conversation c = conversations.findByKey(key).orElse(null);
        if (c == null) {
            c = new Conversation();
            c.setKey(key);
            c.setType(ConversationType.DIRECT);
            c.setParticipantIds(new ArrayList<>(List.of(me, other)));
            c.setRequestedBy(me);
            c.setStatus(knowEachOther(me, other) ? ConversationStatus.ACTIVE : ConversationStatus.REQUEST);
            try {
                c = conversations.save(c);
            } catch (DuplicateKeyException e) {
                c = conversations.findByKey(key).orElseThrow(() -> e);
            }
            if (c.getStatus() == ConversationStatus.REQUEST) {
                notifications.send(other, NotificationType.MESSAGE,
                        directory.one(me).displayName() + " quiere enviarte un mensaje", "/mensajes/" + c.getId());
            }
        }
        send(me, c.getId(), req.content());
        return get(me, c.getId());
    }

    public MessageDto send(String me, String conversationId, String rawContent) {
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty() || content.length() > MAX_LENGTH) {
            throw ApiException.badRequest("INVALID_MESSAGE", "El mensaje debe tener entre 1 y " + MAX_LENGTH + " caracteres");
        }
        Conversation c = requireParticipant(me, conversationId);
        if (c.getType() == ConversationType.DIRECT) {
            checkCanSend(me, c);
        }
        Message m = new Message();
        m.setConversationId(conversationId);
        m.setSenderId(me);
        m.setContent(content);
        m = messages.save(m);
        mongo.updateFirst(byId(conversationId), new Update()
                .set("lastMessage", content.length() > 120 ? content.substring(0, 120) + "…" : content)
                .set("lastSenderId", me).set("lastMessageAt", m.getCreatedAt())
                .set("readAt." + me, m.getCreatedAt()), Conversation.class);
        MessageDto dto = new MessageDto(m.getId(), conversationId, directory.one(me), content, m.getCreatedAt());
        // También al remitente: puede tener la conversación abierta en otro dispositivo.
        c.getParticipantIds().forEach(p -> broker.convertAndSendToUser(p, "/queue/messages", dto));
        return dto;
    }

    public PageResponse<ConversationDto> list(String me, PageParams params) {
        Page<Conversation> page = conversations.findByParticipantIds(me,
                params.toPageable(Sort.by(Sort.Direction.DESC, "lastMessageAt")));
        return PageResponse.of(toDtos(me, page.getContent()), params, page.getTotalElements());
    }

    public ConversationDto get(String me, String id) {
        return toDtos(me, List.of(requireParticipant(me, id))).get(0);
    }

    /** Mensajes del más reciente al más antiguo. */
    public PageResponse<MessageDto> messages(String me, String id, PageParams params) {
        requireParticipant(me, id);
        Page<Message> page = messages.findByConversationId(id, params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<String, PersonDto> people = directory.byIds(page.map(Message::getSenderId).getContent());
        return PageResponse.of(page.getContent().stream().map(m -> new MessageDto(m.getId(), id,
                people.getOrDefault(m.getSenderId(), UserDirectory.unknown(m.getSenderId())),
                m.getStatus() == ModerationStatus.VISIBLE ? m.getContent() : "Mensaje retirado por moderación",
                m.getCreatedAt())).toList(), params, page.getTotalElements());
    }

    public void markRead(String me, String id) {
        requireParticipant(me, id);
        mongo.updateFirst(byId(id), new Update().set("readAt." + me, Instant.now()), Conversation.class);
    }

    /** Responde a una solicitud de mensaje. Se puede aceptar más tarde una rechazada. */
    public ConversationDto respond(String me, String id, boolean accepted) {
        Conversation c = requireParticipant(me, id);
        if (c.getType() != ConversationType.DIRECT || c.getStatus() == ConversationStatus.ACTIVE || me.equals(c.getRequestedBy())) {
            throw ApiException.conflict("NO_MESSAGE_REQUEST", "No hay ninguna solicitud que responder");
        }
        setStatus(id, accepted ? ConversationStatus.ACTIVE : ConversationStatus.DECLINED);
        if (accepted) {
            notifications.send(c.getRequestedBy(), NotificationType.MESSAGE,
                    directory.one(me).displayName() + " ha aceptado tu solicitud de mensaje", "/mensajes/" + id);
        }
        return get(me, id);
    }

    /** El chat del equipo se crea y se actualiza cuando cambian los miembros activos. */
    @EventListener
    public void onTeamChanged(TeamChangedEvent event) {
        Project p = event.project();
        mongo.upsert(Query.query(Criteria.where("key").is("project:" + p.getId())), new Update()
                .set("participantIds", p.activeMemberIds()).set("title", p.getName())
                .setOnInsert("type", ConversationType.PROJECT).setOnInsert("status", ConversationStatus.ACTIVE)
                .setOnInsert("projectId", p.getId()).setOnInsert("lastMessageAt", Instant.now()), Conversation.class);
    }

    public Conversation requireParticipant(String me, String id) {
        return conversations.findById(id).filter(c -> c.getParticipantIds().contains(me))
                .orElseThrow(() -> ApiException.notFound("CONVERSATION_NOT_FOUND", "Conversación no encontrada"));
    }

    public void moderate(String messageId) {
        mongo.updateFirst(byId(messageId), new Update().set("status", ModerationStatus.REMOVED), Message.class);
    }

    // ---------------------------------------------------------------- utilidades

    private void checkCanSend(String me, Conversation c) {
        String other = other(me, c);
        if (contacts.isBlocked(me, other)) {
            throw ApiException.forbidden("CONVERSATION_BLOCKED", "No puedes escribir en esta conversación");
        }
        if (directory.byIds(List.of(other)).isEmpty()) {
            throw ApiException.forbidden("ACCOUNT_DELETED", "Esta persona ya no tiene cuenta en Devown");
        }
        if (c.getStatus() == ConversationStatus.ACTIVE) {
            return;
        }
        // Responder a la solicitud, o haberse hecho contactos después, equivale a aceptarla.
        if (!me.equals(c.getRequestedBy()) || knowEachOther(me, other)) {
            setStatus(c.getId(), ConversationStatus.ACTIVE);
        } else if (c.getLastMessageAt() != null) {
            throw ApiException.forbidden("MESSAGE_REQUEST_PENDING", "Podrás escribir más cuando acepte tu solicitud");
        }
    }

    private boolean knowEachOther(String a, String b) {
        return contacts.areContacts(a, b) || mongo.exists(Query.query(new Criteria().andOperator(
                Criteria.where("members").elemMatch(Criteria.where("userId").is(a).and("status").is(MemberStatus.ACTIVE)),
                Criteria.where("members").elemMatch(Criteria.where("userId").is(b).and("status").is(MemberStatus.ACTIVE)))),
                Project.class);
    }

    private void setStatus(String id, ConversationStatus status) {
        mongo.updateFirst(byId(id), new Update().set("status", status), Conversation.class);
    }

    private static String other(String me, Conversation c) {
        return c.getParticipantIds().stream().filter(p -> !p.equals(me)).findFirst().orElse(me);
    }

    private static Query byId(String id) {
        return Query.query(Criteria.where("_id").is(id));
    }

    private List<ConversationDto> toDtos(String me, List<Conversation> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream()
                .filter(c -> c.getType() == ConversationType.DIRECT).map(c -> other(me, c)).toList());
        Set<String> blocked = contacts.blockedWith(me);
        return list.stream().map(c -> {
            boolean direct = c.getType() == ConversationType.DIRECT;
            String otherId = direct ? other(me, c) : null;
            PersonDto other = direct ? people.getOrDefault(otherId, UserDirectory.unknown(otherId)) : null;
            boolean requester = me.equals(c.getRequestedBy());
            // Quien envió la solicitud no sabe si la han rechazado.
            ConversationStatus status = requester && c.getStatus() == ConversationStatus.DECLINED
                    ? ConversationStatus.REQUEST : c.getStatus();
            Instant read = c.getReadAt().get(me);
            boolean unread = c.getLastSenderId() != null && !me.equals(c.getLastSenderId())
                    && (read == null || read.isBefore(c.getLastMessageAt()));
            return new ConversationDto(c.getId(), c.getType(), status, direct ? other.displayName() : c.getTitle(),
                    other, c.getProjectId(), c.getLastMessage(), c.getLastMessageAt(), unread,
                    direct && !requester && c.getStatus() != ConversationStatus.ACTIVE,
                    !direct || (people.containsKey(otherId) && !blocked.contains(otherId) && (c.getStatus() == ConversationStatus.ACTIVE || !requester)));
        }).toList();
    }
}
