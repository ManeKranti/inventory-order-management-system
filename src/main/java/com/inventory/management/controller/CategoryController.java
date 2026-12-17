package com.inventory.management.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.inventory.management.dto.CategoryRequest;
import com.inventory.management.dto.CategoryResponse;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.service.CategoryService;

import jakarta.validation.Valid;

/**
 * Web pages for categories (ADMIN only, see SecurityConfig).
 * The controller only moves data between the pages and the service.
 */
@Controller
@RequestMapping("/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", categoryService.findAll());
        return "categories/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("categoryForm", new CategoryRequest());
        model.addAttribute("editMode", false);
        return "categories/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("categoryForm") CategoryRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                CategoryResponse created = categoryService.create(form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Category \"" + created.getName() + "\" was added successfully.");
                return "redirect:/categories";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("name", "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("editMode", false);
        return "categories/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("categoryForm", categoryService.getRequestForEdit(id));
        model.addAttribute("editMode", true);
        model.addAttribute("categoryId", id);
        return "categories/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") Long id,
                         @Valid @ModelAttribute("categoryForm") CategoryRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                CategoryResponse updated = categoryService.update(id, form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Category \"" + updated.getName() + "\" was updated successfully.");
                return "redirect:/categories";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("name", "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("editMode", true);
        model.addAttribute("categoryId", id);
        return "categories/form";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        CategoryResponse category = categoryService.findById(id);
        try {
            categoryService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Category \"" + category.getName() + "\" was deleted.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/categories";
    }
}