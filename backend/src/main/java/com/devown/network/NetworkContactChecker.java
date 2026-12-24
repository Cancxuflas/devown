package com.devown.network;

import com.devown.network.model.Contact;
import com.devown.network.model.ContactStatus;
import com.devown.user.ContactChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class NetworkContactChecker implements ContactChecker {

    private final ContactRepository contacts;
    private final BlockRepository blocks;

    @Override
    public boolean areContacts(String a, String b) {
        Contact pair = Contact.between(a, b);
        return contacts.findByUserAAndUserB(pair.getUserA(), pair.getUserB())
                .filter(c -> c.getStatus() == ContactStatus.ACCEPTED)
                .isPresent();
    }

    @Override
    public boolean isBlocked(String a, String b) {
        return blocks.existsByBlockerIdAndBlockedId(a, b) || blocks.existsByBlockerIdAndBlockedId(b, a);
    }

    @Override
    public Set<String> blockedWith(String userId) {
        return blocks.findInvolving(userId).stream()
                .map(b -> b.getBlockerId().equals(userId) ? b.getBlockedId() : b.getBlockerId())
                .collect(Collectors.toSet());
    }

    @Override
    public Set<String> contactIds(String userId) {
        return contacts.findOf(userId, ContactStatus.ACCEPTED).stream()
                .map(c -> c.other(userId))
                .collect(Collectors.toSet());
    }
}
