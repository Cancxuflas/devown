package com.devown.user;

import java.util.Set;

/** Relaciones entre usuarios que condicionan la visibilidad. La implementación está en el módulo "network". */
public interface ContactChecker {

    /** Contactos aceptados por ambas partes. */
    boolean areContacts(String userIdA, String userIdB);

    /** Hay un bloqueo entre ambos, en cualquiera de los dos sentidos. */
    boolean isBlocked(String userIdA, String userIdB);

    /** Usuarios a los que he bloqueado o que me han bloqueado. */
    Set<String> blockedWith(String userId);

    Set<String> contactIds(String userId);
}
