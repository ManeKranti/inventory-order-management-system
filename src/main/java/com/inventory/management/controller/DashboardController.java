package com.inventory.management.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.DashboardService;

/**
 * The dashboards. After login everyone lands on /dashboard and is sent to the dashboard of their role.
 * /admin/** and /staff/** are protected by SecurityConfig.
 */
@Controller
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** After login everyone lands here and is sent to the dashboard for their role. */
    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser == null) {
            return "redirect:/login";
        }
        return currentUser.isAdmin() ? "redirect:/admin/dashboard" : "redirect:/staff/dashboard";
    }

    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {
        model.addAttribute("dashboard", dashboardService.getAdminDashboard());
        return "admin/dashboard";
    }

    @GetMapping("/staff/dashboard")
    public String staffDashboard(Model model) {
        model.addAttribute("dashboard", dashboardService.getStaffDashboard());
        return "staff/dashboard";
    }
}