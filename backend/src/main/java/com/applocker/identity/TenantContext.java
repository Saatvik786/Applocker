package com.applocker.identity;

import java.util.UUID;

public final class TenantContext {

    public enum AuthMode {
        SESSION,
        ADMIN_BEARER,
        NONE
    }

    private static final ThreadLocal<Holder> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setSession(UUID userId, UUID tenantId, String email, String tenantName) {
        CURRENT.set(new Holder(AuthMode.SESSION, userId, tenantId, email, tenantName));
    }

    public static void setAdminBearer() {
        CURRENT.set(new Holder(AuthMode.ADMIN_BEARER, null, null, null, null));
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static AuthMode authMode() {
        Holder holder = CURRENT.get();
        return holder == null ? AuthMode.NONE : holder.authMode();
    }

    public static UUID requireTenantId() {
        UUID tenantId = tenantId();
        if (tenantId == null) {
            throw new IllegalStateException("No tenant in context");
        }
        return tenantId;
    }

    public static UUID tenantId() {
        Holder holder = CURRENT.get();
        return holder == null ? null : holder.tenantId();
    }

    /** Session tenant, or the legacy platform tenant when using the operator bearer. */
    public static UUID effectiveTenantId() {
        if (authMode() == AuthMode.ADMIN_BEARER) {
            return PlatformTenants.LEGACY;
        }
        return requireTenantId();
    }

    public static UUID userId() {
        Holder holder = CURRENT.get();
        return holder == null ? null : holder.userId();
    }

    public static String email() {
        Holder holder = CURRENT.get();
        return holder == null ? null : holder.email();
    }

    public static String tenantName() {
        Holder holder = CURRENT.get();
        return holder == null ? null : holder.tenantName();
    }

    private record Holder(AuthMode authMode, UUID userId, UUID tenantId, String email, String tenantName) {
    }
}