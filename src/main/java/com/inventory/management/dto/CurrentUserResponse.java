package com.inventory.management.dto;

/**
 * The logged-in user, as returned by GET /api/auth/me.
 */
public class CurrentUserResponse {

    private final Long id;
    private final String username;
    private final String fullName;
    private final String role;

    public CurrentUserResponse(Long id, String username, String fullName, String role) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRole() {
        return role;
    }
}