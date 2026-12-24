package com.devown.user;

/**
 * Indica si dos usuarios son contactos (aceptados por ambas partes).
 * La implementación real llegará con el módulo "network"; hasta entonces nadie es contacto de nadie,
 * así que la visibilidad CONTACTS se comporta como PRIVATE para terceros.
 */
public interface ContactChecker {

    boolean areContacts(String userIdA, String userIdB);
}
