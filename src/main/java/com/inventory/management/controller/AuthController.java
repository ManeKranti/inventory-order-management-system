package com.inventory.management.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.inventory.management.security.CustomUserDetails;

@Controller
public class AuthController {

    /** The home address sends people to their dashboard (or to login first). */
    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String loginPage(@AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser != null) {
            return "redirect:/dashboard";
        }
        return "login";
    }

    // RequestMapping (not GetMapping) because Spring Security may forward a POST here too.
    @RequestMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }
}