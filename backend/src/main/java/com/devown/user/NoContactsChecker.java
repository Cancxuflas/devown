package com.devown.user;

import org.springframework.stereotype.Component;

/** Implementación provisional: se sustituirá cuando exista el módulo de contactos. */
@Component
public class NoContactsChecker implements ContactChecker {

    @Override
    public boolean areContacts(String userIdA, String userIdB) {
        return false;
    }
}
