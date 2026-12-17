package com.inventory.management.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks that the two dashboard pages render with real data and show the right things per role.
 */
@SpringBootTest
@Transactional
class DashboardWebTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private RequestPostProcessor adminUser() {
        return user(customUserDetailsService.loadUserByUsername("admin"));
    }

    private RequestPostProcessor staffUser() {
        return user(customUserDetailsService.loadUserByUsername("staff1"));
    }

    @Test
    void adminDashboardShowsCardsChartsAndLists() throws Exception {
        MvcResult result = mockMvc.perform(get("/admin/dashboard").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attributeExists("dashboard"))
                .andReturn();

        String html = result.getResponse().getContentAsString();
        assertTrue(html.contains("Total Sales"));
        assertTrue(html.contains("69,396.00"));
        assertTrue(html.contains("id=\"salesChart\""));
        assertTrue(html.contains("id=\"statusChart\""));
        assertTrue(html.contains("ORD-20261201-002"));
        assertTrue(html.contains("OFF-003"));
        assertTrue(html.contains("Suppliers"));
    }

    @Test
    void staffDashboardHasNoSalesTotalsOrCharts() throws Exception {
        MvcResult result = mockMvc.perform(get("/staff/dashboard").with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("staff/dashboard"))
                .andExpect(model().attributeExists("dashboard"))
                .andReturn();

        String html = result.getResponse().getContentAsString();
        assertTrue(html.contains("ORD-20261201-002"));
        assertTrue(html.contains("OFF-003"));
        assertTrue(html.contains("Pending Orders"));
        assertFalse(html.contains("Total Sales"));
        assertFalse(html.contains("id=\"salesChart\""));
        assertFalse(html.contains("69,396.00"));
    }

    @Test
    void sidebarShowsUsersLinkOnlyToAdmin() throws Exception {
        String adminHtml = mockMvc.perform(get("/admin/dashboard").with(adminUser()))
                .andReturn().getResponse().getContentAsString();
        assertTrue(adminHtml.contains("/users"));

        String staffHtml = mockMvc.perform(get("/staff/dashboard").with(staffUser()))
                .andReturn().getResponse().getContentAsString();
        assertFalse(staffHtml.contains("href=\"/users\""));
        assertFalse(staffHtml.contains("href=\"/suppliers\""));
    }
}