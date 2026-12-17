package com.inventory.management.controller;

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

import com.inventory.management.dto.CustomerRequest;
import com.inventory.management.dto.CustomerResponse;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.service.CustomerService;

import jakarta.validation.Valid;

/**
 * Web pages for customers. ADMIN and STAFF can view, search and register.
 * Only ADMIN can edit (see SecurityConfig).
 */
@Controller
@RequestMapping("/customers")
public class CustomerController {

    private static final int PAGE_SIZE = 10;

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public String list(@RequestParam(name = "keyword", required = false) String keyword,
                       @RequestParam(name = "page", defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("customers", customerService.search(keyword, page, PAGE_SIZE));
        model.addAttribute("keyword", keyword);
        return "customers/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Model model) {
        model.addAttribute("customer", customerService.findById(id));
        model.addAttribute("history", customerService.getOrderHistory(id));
        return "customers/detail";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("customerForm", new CustomerRequest());
        model.addAttribute("editMode", false);
        return "customers/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("customerForm") CustomerRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                CustomerResponse created = customerService.create(form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Customer \"" + created.getName() + "\" was added successfully.");
                return "redirect:/customers";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("editMode", false);
        return "customers/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("customerForm", customerService.getRequestForEdit(id));
        model.addAttribute("editMode", true);
        model.addAttribute("customerId", id);
        return "customers/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") Long id,
                         @Valid @ModelAttribute("customerForm") CustomerRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                CustomerResponse updated = customerService.update(id, form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Customer \"" + updated.getName() + "\" was updated successfully.");
                return "redirect:/customers";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("editMode", true);
        model.addAttribute("customerId", id);
        return "customers/form";
    }
}