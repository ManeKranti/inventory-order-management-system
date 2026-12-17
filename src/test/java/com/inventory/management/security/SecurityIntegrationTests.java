package com.inventory.management.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.entity.User;
import com.inventory.management.repository.UserRepository;

/**
 * Checks login, roles, CSRF and logout against the sample users from 02_sample_data.sql.
 * Every test runs in a transaction that is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class SecurityIntegrationTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ---------- Anonymous visitors ----------

    @Test
    void anonymousVisitorIsSentToLoginPage() throws Exception {
        // Spring Security redirects to the relative address "/login"
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void loginPageIsPublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));
    }

    // ---------- Login ----------

    @Test
    void adminCanLogInWithCorrectPassword() throws Exception {
        mockMvc.perform(formLogin("/login").user("admin").password("Admin@123"))
                .andExpect(authenticated().withRoles("ADMIN"))
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void staffCanLogInWithCorrectPassword() throws Exception {
        mockMvc.perform(formLogin("/login").user("staff1").password("Staff@123"))
                .andExpect(authenticated().withRoles("STAFF"))
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mockMvc.perform(formLogin("/login").user("admin").password("wrong-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void unknownUserIsRejected() throws Exception {
        mockMvc.perform(formLogin("/login").user("nobody").password("Admin@123"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        User staff2 = userRepository.findByUsername("staff2").orElseThrow();
        staff2.setEnabled(false);
        userRepository.saveAndFlush(staff2);

        mockMvc.perform(formLogin("/login").user("staff2").password("Staff@123"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    // ---------- Role-based access ----------

    @Test
    void dashboardRedirectsToThePageOfTheRole() throws Exception {
        UserDetails admin = customUserDetailsService.loadUserByUsername("admin");
        UserDetails staff = customUserDetailsService.loadUserByUsername("staff1");

        mockMvc.perform(get("/dashboard").with(user(admin)))
                .andExpect(redirectedUrl("/admin/dashboard"));

        mockMvc.perform(get("/dashboard").with(user(staff)))
                .andExpect(redirectedUrl("/staff/dashboard"));
    }

    @Test
    void adminPagesAreOnlyForAdmin() throws Exception {
        UserDetails admin = customUserDetailsService.loadUserByUsername("admin");
        UserDetails staff = customUserDetailsService.loadUserByUsername("staff1");

        mockMvc.perform(get("/admin/dashboard").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attributeExists("currentUser"))
                .andExpect(model().attribute("isAdmin", true));

        mockMvc.perform(get("/admin/dashboard").with(user(staff)))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffPagesAreOnlyForStaff() throws Exception {
        UserDetails admin = customUserDetailsService.loadUserByUsername("admin");
        UserDetails staff = customUserDetailsService.loadUserByUsername("staff1");

        mockMvc.perform(get("/staff/dashboard").with(user(staff)))
                .andExpect(status().isOk())
                .andExpect(view().name("staff/dashboard"))
                .andExpect(model().attribute("isAdmin", false));

        mockMvc.perform(get("/staff/dashboard").with(user(admin)))
                .andExpect(status().isForbidden());
    }

    // ---------- CSRF and logout ----------

    @Test
    void loginWithoutCsrfTokenIsBlocked() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutNeedsCsrfTokenAndThenRedirectsToLogin() throws Exception {
        UserDetails admin = customUserDetailsService.loadUserByUsername("admin");

        mockMvc.perform(post("/logout").with(user(admin)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/logout").with(csrf()).with(user(admin)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));
    }

    // ---------- Passwords and user loading ----------

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        User admin = userRepository.findByUsername("admin").orElseThrow();

        assertNotEquals("Admin@123", admin.getPassword());
        assertTrue(admin.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("Admin@123", admin.getPassword()));
        assertFalse(passwordEncoder.matches("wrong-password", admin.getPassword()));
    }

    @Test
    void userDetailsServiceLoadsRoleAsAuthority() {
        UserDetails admin = customUserDetailsService.loadUserByUsername("admin");
        assertEquals("admin", admin.getUsername());
        assertTrue(admin.isEnabled());
        assertEquals("ROLE_ADMIN", admin.getAuthorities().iterator().next().getAuthority());

        UserDetails staff = customUserDetailsService.loadUserByUsername("staff2");
        assertEquals("ROLE_STAFF", staff.getAuthorities().iterator().next().getAuthority());

        assertThrows(UsernameNotFoundException.class,
                () -> customUserDetailsService.loadUserByUsername("nobody"));
    }
}