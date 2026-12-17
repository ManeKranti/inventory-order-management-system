package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.UserCreateRequest;
import com.inventory.management.dto.UserEditRequest;
import com.inventory.management.dto.UserResponse;
import com.inventory.management.entity.User;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.UserRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks UserService against the sample data. Every test is rolled back.
 * All tests run as ADMIN unless a test says otherwise.
 */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class UserServiceTests {

    @Autowired
    private UserService userService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    // ---------- helpers ----------

    private Long idOf(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    private UserCreateRequest createRequest(String username, String email, String role) {
        UserCreateRequest request = new UserCreateRequest();
        request.setUsername(username);
        request.setFullName("New Person");
        request.setEmail(email);
        request.setPhone("98900 00099");
        request.setRoleName(role);
        request.setPassword("Welcome123");
        request.setConfirmPassword("Welcome123");
        return request;
    }

    private UserEditRequest editRequest(String fullName, String email, String role) {
        UserEditRequest request = new UserEditRequest();
        request.setFullName(fullName);
        request.setEmail(email);
        request.setPhone("9890000002");
        request.setRoleName(role);
        return request;
    }

    // ---------- reading ----------

    @Test
    void searchFindsUsersSortedByName() {
        List<UserResponse> all = userService.search(null);
        assertEquals(3, all.size());
        assertEquals("Priya Patil", all.get(0).getFullName());
        assertEquals("Rahul Sharma", all.get(1).getFullName());
        assertEquals("System Administrator", all.get(2).getFullName());

        assertEquals(1, userService.search("rahul").size());
        assertEquals(1, userService.search("STAFF2").size());
        assertEquals(3, userService.search("ims.example").size());
        assertEquals(3, userService.search("   ").size());
    }

    @Test
    void unknownUserIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> userService.findById(999999L));
    }

    // ---------- creating ----------

    @Test
    void createUserStoresABcryptHashAndTheUserCanLogIn() {
        UserResponse created = userService.create(createRequest("staff3", "staff3@ims.example.com", "STAFF"));

        assertNotNull(created.getId());
        assertEquals("staff3", created.getUsername());
        assertEquals("STAFF", created.getRoleName());
        assertEquals("9890000099", created.getPhone());
        assertTrue(created.isEnabled());

        User saved = userRepository.findByUsername("staff3").orElseThrow();
        assertNotEquals("Welcome123", saved.getPassword());
        assertTrue(saved.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("Welcome123", saved.getPassword()));

        UserDetails details = customUserDetailsService.loadUserByUsername("staff3");
        assertEquals("ROLE_STAFF", details.getAuthorities().iterator().next().getAuthority());
        assertTrue(details.isEnabled());
    }

    @Test
    void duplicateUsernameAndEmailAreRejectedIgnoringCase() {
        DuplicateResourceException username = assertThrows(DuplicateResourceException.class,
                () -> userService.create(createRequest("ADMIN", "other@ims.example.com", "STAFF")));
        assertEquals("username", username.getField());

        DuplicateResourceException email = assertThrows(DuplicateResourceException.class,
                () -> userService.create(createRequest("staff9", "STAFF1@IMS.EXAMPLE.COM", "STAFF")));
        assertEquals("email", email.getField());
    }

    // ---------- updating ----------

    @Test
    void updateChangesDetailsButNotTheUsername() {
        Long id = idOf("staff2");
        Long adminId = idOf("admin");

        UserResponse updated = userService.update(id,
                editRequest("Priya Patil Updated", "priya.new@ims.example.com", "ADMIN"), adminId);

        assertEquals("Priya Patil Updated", updated.getFullName());
        assertEquals("priya.new@ims.example.com", updated.getEmail());
        assertEquals("ADMIN", updated.getRoleName());
        assertEquals("staff2", updated.getUsername());

        // The email of another user is refused
        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> userService.update(id, editRequest("Priya", "staff1@ims.example.com", "ADMIN"), adminId));
        assertEquals("email", error.getField());

        // Keeping the own email is fine
        assertEquals("priya.new@ims.example.com",
                userService.update(id, editRequest("Priya Again", "priya.new@ims.example.com", "ADMIN"), adminId)
                        .getEmail());
    }

    @Test
    void administratorCannotChangeTheOwnRole() {
        Long adminId = idOf("admin");

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> userService.update(adminId,
                        editRequest("System Administrator", "admin@ims.example.com", "STAFF"), adminId));

        assertEquals("roleName", error.getField());
        assertEquals("ADMIN", userRepository.findByUsername("admin").orElseThrow().getRole().getName());

        // Changing other details of the own account is allowed
        UserResponse updated = userService.update(adminId,
                editRequest("System Administrator", "admin@ims.example.com", "ADMIN"), adminId);
        assertEquals("ADMIN", updated.getRoleName());
    }

    // ---------- enabling, disabling and passwords ----------

    @Test
    void disabledUserCannotLogInAndCanBeEnabledAgain() {
        Long staff2 = idOf("staff2");
        Long adminId = idOf("admin");

        UserResponse disabled = userService.setEnabled(staff2, false, adminId);
        assertFalse(disabled.isEnabled());
        assertFalse(customUserDetailsService.loadUserByUsername("staff2").isEnabled());

        UserResponse enabled = userService.setEnabled(staff2, true, adminId);
        assertTrue(enabled.isEnabled());
        assertTrue(customUserDetailsService.loadUserByUsername("staff2").isEnabled());
    }

    @Test
    void administratorCannotDisableTheOwnAccount() {
        Long adminId = idOf("admin");

        assertThrows(BusinessRuleException.class, () -> userService.setEnabled(adminId, false, adminId));
        assertTrue(userRepository.findByUsername("admin").orElseThrow().isEnabled());
    }

    @Test
    void resetPasswordStoresANewHash() {
        Long id = idOf("staff1");
        String oldHash = userRepository.findByUsername("staff1").orElseThrow().getPassword();

        userService.resetPassword(id, "Fresh12345");

        String newHash = userRepository.findByUsername("staff1").orElseThrow().getPassword();
        assertNotEquals(oldHash, newHash);
        assertTrue(passwordEncoder.matches("Fresh12345", newHash));
        assertFalse(passwordEncoder.matches("Staff@123", newHash));
    }

    // ---------- STAFF ----------

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCannotUseUserService() {
        assertThrows(AccessDeniedException.class, () -> userService.search(null));
        assertThrows(AccessDeniedException.class, () -> userService.findById(1L));
        assertThrows(AccessDeniedException.class,
                () -> userService.create(createRequest("staff8", "staff8@ims.example.com", "STAFF")));
        assertThrows(AccessDeniedException.class, () -> userService.setEnabled(2L, false, 1L));
        assertThrows(AccessDeniedException.class, () -> userService.resetPassword(2L, "Fresh12345"));
    }
}