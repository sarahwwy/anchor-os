package com.anchoros.auth;

/**
 * 线程级当前登录用户上下文。未登录单人本地模式下默认回落到 userId = 1L，
 * 保证单人零配置体验与旧接口完全兼容；登录任意账号后立即按 userId 严格隔离。
 */
public final class UserContext {

    public static final long DEFAULT_USER_ID = 1L;
    private static final ThreadLocal<AuthUser> HOLDER = new ThreadLocal<>();

    private UserContext() {}

    public static void set(AuthUser user) {
        HOLDER.set(user);
    }

    public static AuthUser get() {
        return HOLDER.get();
    }

    public static Long currentUserId() {
        AuthUser u = HOLDER.get();
        return u != null && u.id() != null ? u.id() : DEFAULT_USER_ID;
    }

    public static boolean isAuthenticated() {
        return HOLDER.get() != null;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
