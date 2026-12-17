package com.inventory.management.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.entity.User;
import com.inventory.management.repository.UserRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks the user pages: who may open them, validation and the main actions.
 * Every test is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class UserWebTests {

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

    // ---------- helpers ----------

    private RequestPostProcessor adminUser() {
        return user(customUserDetailsService.loadUserByUsername("admin"));
    }

    private RequestPostProcessor staffUser() {
        return user(customUserDetailsService.loadUserByUsername("staff1"));
    }

    private Long idOf(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    // ---------- access ----------

    @Test
    void anonymousVisitorIsSentToLogin() throws Exception {
        mockMvc.perform(get("/users"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void staffCannotOpenUserPages() throws Exception {
        Long id = idOf("staff2");

        mockMvc.perform(get("/users").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/users/new").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/users/" + id + "/edit").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/users/" + id + "/password").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/users").with(csrf()).with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/users/" + id + "/disable").with(csrf()).with(staffUser()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanOpenUserPages() throws Exception {
        Long id = idOf("staff2");

        mockMvc.perform(get("/users").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("users/list"))
                .andExpect(model().attributeExists("users"));

        mockMvc.perform(get("/users/new").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("users/form"))
                .andExpect(model().attribute("editMode", false));

        mockMvc.perform(get("/users/" + id + "/edit").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("users/form"))
                .andExpect(model().attribute("editMode", true));

        mockMvc.perform(get("/users/" + id + "/password").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("users/password"));
    }

    // ---------- creating ----------

    @Test
    void adminCanCreateUser() throws Exception {
        mockMvc.perform(post("/users").with(csrf()).with(adminUser())
                        .param("username", "webuser")
                        .param("fullName", "Web User")
                        .param("email", "webuser@ims.example.com")
                        .param("phone", "98900 00088")
                        .param("roleName", "STAFF")
                        .param("password", "Welcome123")
                        .param("confirmPassword", "Welcome123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("successMessage"));

        User saved = userRepository.findByUsername("webuser").orElseThrow();
        assertEquals("STAFF", saved.getRole().getName());
        assertEquals("9890000088", saved.getPhone());
        assertTrue(passwordEncoder.matches("Welcome123", saved.getPassword()));
    }

    @Test
    void invalidUserFormShowsErrors() throws Exception {
        // Empty fields, a weak password and two passwords that do not match
        mockMvc.perform(post("/users").with(csrf()).with(adminUser())
                        .param("username", "ab")
                        .param("fullName", "")
                        .param("email", "bad")
                        .param("roleName", "")
                        .param("password", "abc")
                        .param("confirmPassword", "different"))
                .andExpect(status().isOk())
                .andExpect(view().name("users/form"))
                .andExpect(model().attributeHasFieldErrors("userForm",
                        "username", "fullName", "email", "roleName", "password"));

        // A good password that is typed differently the second time
        mockMvc.perform(post("/users").with(csrf()).with(adminUser())
                        .param("username", "webuser2")
                        .param("fullName", "Web User")
                        .param("email", "webuser2@ims.example.com")
                        .param("roleName", "STAFF")
                        .param("password", "Welcome123")
                        .param("confirmPassword", "Welcome124"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("userForm", "passwordConfirmed"));

        assertFalse(userRepository.findByUsername("webuser2").isPresent());
    }

    @Test
    void duplicateUsernameShowsErrorOnTheForm() throws Exception {
        mockMvc.perform(post("/users").with(csrf()).with(adminUser())
                        .param("username", "admin")
                        .param("fullName", "Copy Admin")
                        .param("email", "copy@ims.example.com")
                        .param("roleName", "STAFF")
                        .param("password", "Welcome123")
                        .param("confirmPassword", "Welcome123"))
                .andExpect(status().isOk())
                .andExpect(view().name("users/form"))
                .andExpect(model().attributeHasFieldErrors("userForm", "username"));
    }

    // ---------- editing ----------

    @Test
    void adminCanEditAUserButNotTheOwnRole() throws Exception {
        Long staff2 = idOf("staff2");

        mockMvc.perform(post("/users/" + staff2).with(csrf()).with(adminUser())
                        .param("fullName", "Priya Patil Edited")
                        .param("email", "priya.edited@ims.example.com")
                        .param("phone", "9890000003")
                        .param("roleName", "STAFF"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals("Priya Patil Edited", userRepository.findById(staff2).orElseThrow().getFullName());

        // Changing the own role shows an error on the role field
        mockMvc.perform(post("/users/" + idOf("admin")).with(csrf()).with(adminUser())
                        .param("fullName", "System Administrator")
                        .param("email", "admin@ims.example.com")
                        .param("roleName", "STAFF"))
                .andExpect(status().isOk())
                .andExpect(view().name("users/form"))
                .andExpect(model().attributeHasFieldErrors("userForm", "roleName"));
        assertEquals("ADMIN", userRepository.findByUsername("admin").orElseThrow().getRole().getName());
    }

    // ---------- enable, disable and password ----------

    @Test
    void adminCanDisableAndEnableButNotDisableSelf() throws Exception {
        Long staff2 = idOf("staff2");

        mockMvc.perform(post("/users/" + staff2 + "/disable").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("successMessage"));
        assertFalse(userRepository.findById(staff2).orElseThrow().isEnabled());

        mockMvc.perform(post("/users/" + staff2 + "/enable").with(csrf()).with(adminUser()))
                .andExpect(flash().attributeExists("successMessage"));
        assertTrue(userRepository.findById(staff2).orElseThrow().isEnabled());

        mockMvc.perform(post("/users/" + idOf("admin") + "/disable").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        assertTrue(userRepository.findByUsername("admin").orElseThrow().isEnabled());
    }

    @Test
    void adminCanResetAPassword() throws Exception {
        Long staff1 = idOf("staff1");

        // The two passwords differ
        mockMvc.perform(post("/users/" + staff1 + "/password").with(csrf()).with(adminUser())
                        .param("newPassword", "Fresh12345")
                        .param("confirmPassword", "Fresh12346"))
                .andExpect(status().isOk())
                .andExpect(view().name("users/password"))
                .andExpect(model().attributeHasFieldErrors("passwordForm", "passwordConfirmed"));
        assertTrue(passwordEncoder.matches("Staff@123", userRepository.findById(staff1).orElseThrow().getPassword()));

        // A good new password
        mockMvc.perform(post("/users/" + staff1 + "/password").with(csrf()).with(adminUser())
                        .param("newPassword", "Fresh12345")
                        .param("confirmPassword", "Fresh12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"))
                .andExpect(flash().attributeExists("successMessage"));
        assertTrue(passwordEncoder.matches("Fresh12345", userRepository.findById(staff1).orElseThrow().getPassword()));
    }

    @Test
    void unknownUserShowsNotFoundPageAndCsrfIsRequired() throws Exception {
        mockMvc.perform(get("/users/999999/edit").with(adminUser()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));

        mockMvc.perform(post("/users/" + idOf("staff2") + "/disable").with(adminUser()))
                .andExpect(status().isForbidden());
        assertTrue(userRepository.findByUsername("staff2").orElseThrow().isEnabled());
    }
}