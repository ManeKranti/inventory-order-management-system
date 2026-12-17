package com.inventory.management.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.UserCreateRequest;
import com.inventory.management.dto.UserEditRequest;
import com.inventory.management.dto.UserResponse;
import com.inventory.management.entity.Role;
import com.inventory.management.entity.User;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.RoleRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Business logic for users and staff. Every method needs the ADMIN role.
 * Passwords are only ever stored as BCrypt hashes. Users are never deleted, only disabled.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------- reading ----------

    /** All users sorted by full name, or only those matching the keyword (name, username or email). */
    @Transactional(readOnly = true)
    public List<UserResponse> search(String keyword) {
        List<User> users = (keyword == null || keyword.isBlank())
                ? userRepository.findAll(Sort.by("fullName").ascending())
                : userRepository.search(keyword.trim());
        return users.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return toResponse(getUser(id));
    }

    /** Fills the edit form with the current values. */
    @Transactional(readOnly = true)
    public UserEditRequest getEditRequest(Long id) {
        User user = getUser(id);
        UserEditRequest request = new UserEditRequest();
        request.setFullName(user.getFullName());
        request.setEmail(user.getEmail());
        request.setPhone(user.getPhone());
        request.setRoleName(user.getRole().getName());
        return request;
    }

    // ---------- changing ----------

    @Transactional
    public UserResponse create(UserCreateRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("username", "Username \"" + username + "\" is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("email", "A user with email " + email + " already exists");
        }

        User user = new User();
        user.setUsername(username);
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEnabled(true);
        user.setRole(getRole(request.getRoleName()));
        return toResponse(saveUser(user));
    }

    /** Updates name, email, phone and role. The username and password do not change here. */
    @Transactional
    public UserResponse update(Long id, UserEditRequest request, Long currentUserId) {
        User user = getUser(id);
        String email = request.getEmail().trim();

        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateResourceException("email", "A user with email " + email + " already exists");
        }
        if (id.equals(currentUserId) && !user.getRole().getName().equals(request.getRoleName())) {
            throw new BusinessRuleException("roleName", "You cannot change your own role");
        }

        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone());
        user.setRole(getRole(request.getRoleName()));
        return toResponse(saveUser(user));
    }

    /** Enables or disables a user. A disabled user cannot log in. You cannot disable yourself. */
    @Transactional
    public UserResponse setEnabled(Long id, boolean enabled, Long currentUserId) {
        User user = getUser(id);
        if (!enabled && id.equals(currentUserId)) {
            throw new BusinessRuleException("You cannot disable your own account");
        }
        user.setEnabled(enabled);
        return toResponse(saveUser(user));
    }

    /** Sets a new password (stored as a BCrypt hash). */
    @Transactional
    public void resetPassword(Long id, String newPassword) {
        User user = getUser(id);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    // ---------- private helpers ----------

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + id));
    }

    private Role getRole(String roleName) {
        return roleRepository.findByName(roleName)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));
    }

    /** The database also has unique rules; this turns its error into our own message. */
    private User saveUser(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("username", "The username or the email already exists");
        }
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getUsername(), user.getEmail(),
                user.getPhone(), user.getRole().getName(), user.isEnabled(), user.getCreatedAt());
    }
}