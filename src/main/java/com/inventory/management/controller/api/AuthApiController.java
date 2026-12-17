package com.inventory.management.controller.api;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.CurrentUserResponse;
import com.inventory.management.security.CustomUserDetails;

/**
 * Authentication endpoints. Login itself is HTTP Basic (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    /** Returns the user who sent the request. Handy to test a username and password. */
    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return new CurrentUserResponse(currentUser.getId(), currentUser.getUsername(),
                currentUser.getFullName(), currentUser.getRoleName());
    }
}