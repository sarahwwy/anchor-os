package com.anchoros.auth;

public record AuthUser(Long id, String username, String displayName, String role) {
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
