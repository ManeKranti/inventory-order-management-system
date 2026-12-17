package com.inventory.management.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data typed into the "edit user" form. The username and the password cannot be changed here.
 * The setters clean the text: spaces, hyphens and brackets are removed from the phone number,
 * and a blank phone becomes null.
 */
public class UserEditRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 100, message = "Full name must be at most 100 characters")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address",
            regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$")
    @Size(max = 100, message = "Email must be at most 100 characters")
    private String email;

    @Pattern(regexp = "^\\+?[0-9]{10,13}$",
            message = "Enter a valid phone number (10 to 13 digits, optional + at the start)")
    private String phone;

    @NotBlank(message = "Please select a role")
    @Pattern(regexp = "^(ADMIN|STAFF)$", message = "The role must be ADMIN or STAFF")
    private String roleName;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        String cleaned = (phone == null) ? null : phone.replaceAll("[\\s\\-()]", "");
        this.phone = (cleaned == null || cleaned.isEmpty()) ? null : cleaned;
    }

    public String getRoleName() {
        return roleName;
    }

    public void setRoleName(String roleName) {
        this.roleName = roleName;
    }
}