package com.inventory.management.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Data typed into the "add user" form: everything of the edit form plus the username and the password.
 */
public class UserCreateRequest extends UserEditRequest {

    @NotBlank(message = "Username is required")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
            message = "Username must be 3 to 50 characters: letters, digits, dot, hyphen or underscore")
    private String username;

    @NotBlank(message = "Password is required")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,100}$",
            message = "Password must be 8 to 100 characters with at least one letter and one digit")
    private String password;

    private String confirmPassword;

    /** Checked by Bean Validation. Shown as an error on the field "passwordConfirmed". */
    @AssertTrue(message = "The two passwords do not match")
    public boolean isPasswordConfirmed() {
        return password == null || password.equals(confirmPassword);
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }
}