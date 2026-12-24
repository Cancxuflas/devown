package com.devown.organization.model;

/** Nombres de los roles que se crean con cada organización. */
public final class SystemRoles {

    public static final String OWNER = "OWNER";
    public static final String ADMIN = "ADMIN";
    public static final String MEMBER = "MEMBER";

    private SystemRoles() {
    }

    public static boolean isOwner(Role role) {
        return role.isSystem() && OWNER.equals(role.getName());
    }
}
