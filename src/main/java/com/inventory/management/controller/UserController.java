package com.inventory.management.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.inventory.management.dto.PasswordResetRequest;
import com.inventory.management.dto.UserCreateRequest;
import com.inventory.management.dto.UserEditRequest;
import com.inventory.management.dto.UserResponse;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.UserService;

import jakarta.validation.Valid;

/**
 * Web pages for users and staff (ADMIN only, see SecurityConfig).
 */
@Controller
@RequestMapping("/users")
public class UserController {

    private static final List<String> ROLES = List.of("ADMIN", "STAFF");

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // ---------- list ----------

    @GetMapping
    public String list(@RequestParam(name = "keyword", required = false) String keyword, Model model) {
        model.addAttribute("users", userService.search(keyword));
        model.addAttribute("keyword", keyword);
        return "users/list";
    }

    // ---------- create ----------

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("userForm", new UserCreateRequest());
        populateFormModel(model, false, null);
        return "users/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("userForm") UserCreateRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                UserResponse created = userService.create(form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "User \"" + created.getUsername() + "\" was created successfully.");
                return "redirect:/users";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            }
        }
        populateFormModel(model, false, null);
        return "users/form";
    }

    // ---------- edit ----------

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("userForm", userService.getEditRequest(id));
        populateFormModel(model, true, id);
        return "users/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") Long id,
                         @Valid @ModelAttribute("userForm") UserEditRequest form,
                         BindingResult bindingResult,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                UserResponse updated = userService.update(id, form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage",
                        "User \"" + updated.getUsername() + "\" was updated successfully.");
                return "redirect:/users";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            } catch (BusinessRuleException ex) {
                if (ex.getField() != null) {
                    bindingResult.rejectValue(ex.getField(), "rule", ex.getMessage());
                } else {
                    bindingResult.reject("rule", ex.getMessage());
                }
            }
        }
        populateFormModel(model, true, id);
        return "users/form";
    }

    // ---------- enable and disable ----------

    @PostMapping("/{id}/disable")
    public String disable(@PathVariable("id") Long id,
                          @AuthenticationPrincipal CustomUserDetails currentUser,
                          RedirectAttributes redirectAttributes) {
        return changeEnabled(id, false, currentUser, redirectAttributes);
    }

    @PostMapping("/{id}/enable")
    public String enable(@PathVariable("id") Long id,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         RedirectAttributes redirectAttributes) {
        return changeEnabled(id, true, currentUser, redirectAttributes);
    }

    // ---------- password ----------

    @GetMapping("/{id}/password")
    public String passwordForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("passwordForm", new PasswordResetRequest());
        model.addAttribute("targetUser", userService.findById(id));
        return "users/password";
    }

    @PostMapping("/{id}/password")
    public String resetPassword(@PathVariable("id") Long id,
                                @Valid @ModelAttribute("passwordForm") PasswordResetRequest form,
                                BindingResult bindingResult,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        UserResponse target = userService.findById(id);
        if (bindingResult.hasErrors()) {
            model.addAttribute("targetUser", target);
            return "users/password";
        }
        userService.resetPassword(id, form.getNewPassword());
        redirectAttributes.addFlashAttribute("successMessage",
                "The password of \"" + target.getUsername() + "\" was changed.");
        return "redirect:/users";
    }

    // ---------- private helpers ----------

    private String changeEnabled(Long id, boolean enabled, CustomUserDetails currentUser,
                                 RedirectAttributes redirectAttributes) {
        try {
            UserResponse changed = userService.setEnabled(id, enabled, currentUser.getId());
            redirectAttributes.addFlashAttribute("successMessage",
                    "User \"" + changed.getUsername() + "\" was " + (enabled ? "enabled." : "disabled."));
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/users";
    }

    private void populateFormModel(Model model, boolean editMode, Long userId) {
        model.addAttribute("roles", ROLES);
        model.addAttribute("editMode", editMode);
        if (editMode) {
            model.addAttribute("userId", userId);
            model.addAttribute("targetUser", userService.findById(userId));
        }
    }
}