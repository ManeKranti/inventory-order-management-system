package com.inventory.management.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.inventory.management.security.CustomUserDetails;

/**
 * Adds the logged-in user to the model of every page, so any template can use
 * ${currentUser.fullName} and ${isAdmin} (for example to show or hide menu items).
 * Hiding a menu item is only for looks; real protection is in SecurityConfig.
 */
@ControllerAdvice
public class GlobalModelAttributes {

    @ModelAttribute("currentUser")
    public CustomUserDetails currentUser(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return currentUser;
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return currentUser != null && currentUser.isAdmin();
    }
}