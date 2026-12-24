package com.devown.network;

import com.devown.audit.AuditService;
import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.network.dto.ContactRelation;
import com.devown.network.dto.ContactRequestDto;
import com.devown.network.dto.RelationDto;
import com.devown.network.model.Block;
import com.devown.network.model.Contact;
import com.devown.network.model.ContactStatus;
import com.devown.network.model.Follow;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.user.ContactChecker;
import com.devown.user.UserDirectory;
import com.devown.user.UserService;
import com.devown.user.dto.PersonDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class NetworkService {

    private final FollowRepository follows;
    private final ContactRepository contacts;
    private final BlockRepository blocks;
    private final ContactChecker checker;
    private final UserService users;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final AuditService audit;

    // ---------------------------------------------------------------- seguimiento

    public RelationDto relation(String me, String otherId) {
        ContactRelation relation = find(me, otherId).map(c -> {
            if (c.getStatus() == ContactStatus.ACCEPTED) {
                return ContactRelation.ACCEPTED;
            }
            return c.getRequesterId().equals(me) ? ContactRelation.SENT : ContactRelation.RECEIVED;
        }).orElse(ContactRelation.NONE);
        return new RelationDto(follows.existsByFollowerIdAndFollowedId(me, otherId), relation,
                blocks.existsByBlockerIdAndBlockedId(me, otherId));
    }

    public void follow(String me, String otherId) {
        requireOther(me, otherId);
        if (follows.existsByFollowerIdAndFollowedId(me, otherId)) {
            return;
        }
        Follow f = new Follow();
        f.setFollowerId(me);
        f.setFollowedId(otherId);
        try {
            follows.save(f);
        } catch (DuplicateKeyException e) {
            return; // dos pulsaciones simultáneas: ya lo sigue
        }
        notifications.send(otherId, NotificationType.FOLLOW, name(me) + " ha empezado a seguirte", "/perfil/" + me);
    }

    public void unfollow(String me, String otherId) {
        follows.deleteByFollowerIdAndFollowedId(me, otherId);
    }

    public PageResponse<PersonDto> following(String me, PageParams params) {
        Page<Follow> page = follows.findByFollowerId(me, newest(params));
        return people(page.map(Follow::getFollowedId), params);
    }

    public PageResponse<PersonDto> followers(String me, PageParams params) {
        Page<Follow> page = follows.findByFollowedId(me, newest(params));
        return people(page.map(Follow::getFollowerId), params);
    }

    // ---------------------------------------------------------------- contactos

    /** Solicita contacto. Si la otra persona ya lo había solicitado, equivale a aceptar. */
    public RelationDto requestContact(String me, String otherId) {
        requireOther(me, otherId);
        Contact existing = find(me, otherId).orElse(null);
        if (existing != null) {
            if (existing.getStatus() == ContactStatus.PENDING && !existing.getRequesterId().equals(me)) {
                return acceptContact(me, otherId);
            }
            throw ApiException.conflict("CONTACT_EXISTS", "Ya sois contactos o hay una solicitud pendiente");
        }
        Contact c = Contact.between(me, otherId);
        c.setRequesterId(me);
        c.setStatus(ContactStatus.PENDING);
        contacts.save(c);
        notifications.send(otherId, NotificationType.CONTACT, name(me) + " quiere añadirte a sus contactos", "/red");
        return relation(me, otherId);
    }

    public RelationDto acceptContact(String me, String otherId) {
        Contact c = find(me, otherId)
                .filter(x -> x.getStatus() == ContactStatus.PENDING && !x.getRequesterId().equals(me))
                .orElseThrow(() -> ApiException.notFound("CONTACT_REQUEST_NOT_FOUND", "Solicitud no encontrada"));
        c.setStatus(ContactStatus.ACCEPTED);
        contacts.save(c);
        notifications.send(otherId, NotificationType.CONTACT, name(me) + " ha aceptado tu solicitud de contacto",
                "/perfil/" + me);
        return relation(me, otherId);
    }

    /** Rechazar, cancelar o eliminar un contacto. */
    public void removeContact(String me, String otherId) {
        find(me, otherId).ifPresent(contacts::delete);
    }

    public PageResponse<PersonDto> contacts(String me, PageParams params) {
        Page<Contact> page = contacts.findOf(me, ContactStatus.ACCEPTED, newest(params));
        return people(page.map(c -> c.other(me)), params);
    }

    public List<ContactRequestDto> contactRequests(String me) {
        List<Contact> pending = contacts.findOf(me, ContactStatus.PENDING);
        Map<String, PersonDto> people = directory.byIds(pending.stream().map(c -> c.other(me)).toList());
        return pending.stream()
                .filter(c -> people.containsKey(c.other(me)))
                .map(c -> new ContactRequestDto(people.get(c.other(me)), !c.getRequesterId().equals(me), c.getCreatedAt()))
                .toList();
    }

    // ---------------------------------------------------------------- bloqueos

    /** Bloquear elimina el seguimiento y el contacto en ambos sentidos. */
    public void block(String me, String otherId) {
        if (me.equals(otherId)) {
            throw ApiException.badRequest("SELF_ACTION", "No puedes hacer esto contigo mismo");
        }
        users.getOrThrow(otherId);
        if (!blocks.existsByBlockerIdAndBlockedId(me, otherId)) {
            Block b = new Block();
            b.setBlockerId(me);
            b.setBlockedId(otherId);
            blocks.save(b);
            audit.log(me, "USER_BLOCKED", otherId, "Usuario bloqueado");
        }
        unfollow(me, otherId);
        unfollow(otherId, me);
        removeContact(me, otherId);
    }

    public void unblock(String me, String otherId) {
        blocks.deleteByBlockerIdAndBlockedId(me, otherId);
    }

    public List<PersonDto> blocked(String me) {
        return List.copyOf(directory.byIds(blocks.findByBlockerId(me).stream().map(Block::getBlockedId).toList()).values());
    }

    // ---------------------------------------------------------------- utilidades

    private void requireOther(String me, String otherId) {
        if (me.equals(otherId)) {
            throw ApiException.badRequest("SELF_ACTION", "No puedes hacer esto contigo mismo");
        }
        users.requireActive(otherId);
        if (checker.isBlocked(me, otherId)) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado");
        }
    }

    private Optional<Contact> find(String a, String b) {
        Contact pair = Contact.between(a, b);
        return contacts.findByUserAAndUserB(pair.getUserA(), pair.getUserB());
    }

    private String name(String userId) {
        return directory.one(userId).displayName();
    }

    private static Pageable newest(PageParams params) {
        return params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private PageResponse<PersonDto> people(Page<String> ids, PageParams params) {
        Map<String, PersonDto> people = directory.byIds(ids.getContent());
        return PageResponse.of(ids.getContent().stream().map(people::get).filter(Objects::nonNull).toList(),
                params, ids.getTotalElements());
    }
}
