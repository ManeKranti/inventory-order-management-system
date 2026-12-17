package com.inventory.management.dto;

import java.time.LocalDateTime;

/**
 * User data sent to the pages. It never contains the password or its hash.
 */
public class UserResponse {

    private final Long id;
    private final String fullName;
    private final String username;
    private final String email;
    private final String phone;
    private final String roleName;
    private final boolean enabled;
    private final LocalDateTime createdAt;

    public UserResponse(Long id, String fullName, String username, String email, String phone,
                        String roleName, boolean enabled, LocalDateTime createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.username = username;
        this.email = email;
        this.phone = phone;
        this.roleName = roleName;
        this.enabled = enabled;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRoleName() {
        return roleName;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}