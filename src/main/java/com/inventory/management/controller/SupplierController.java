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

import com.inventory.management.dto.SupplierRequest;
import com.inventory.management.dto.SupplierResponse;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.service.SupplierService;

import jakarta.validation.Valid;

/**
 * Web pages for suppliers (ADMIN only, see SecurityConfig).
 */
@Controller
@RequestMapping("/suppliers")
public class SupplierController {

    private static final int PAGE_SIZE = 10;

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    public String list(@RequestParam(name = "keyword", required = false) String keyword,
                       @RequestParam(name = "page", defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("suppliers", supplierService.search(keyword, page, PAGE_SIZE));
        model.addAttribute("keyword", keyword);
        return "suppliers/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Model model) {
        model.addAttribute("supplier", supplierService.findById(id));
        model.addAttribute("products", supplierService.getProducts(id));
        return "suppliers/detail";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("supplierForm", new SupplierRequest());
        model.addAttribute("editMode", false);
        return "suppliers/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("supplierForm") SupplierRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                SupplierResponse created = supplierService.create(form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Supplier \"" + created.getName() + "\" was added successfully.");
                return "redirect:/suppliers";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("editMode", false);
        return "suppliers/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("supplierForm", supplierService.getRequestForEdit(id));
        model.addAttribute("editMode", true);
        model.addAttribute("supplierId", id);
        return "suppliers/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") Long id,
                         @Valid @ModelAttribute("supplierForm") SupplierRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                SupplierResponse updated = supplierService.update(id, form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Supplier \"" + updated.getName() + "\" was updated successfully.");
                return "redirect:/suppliers";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("editMode", true);
        model.addAttribute("supplierId", id);
        return "suppliers/form";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        SupplierResponse supplier = supplierService.findById(id);
        try {
            supplierService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Supplier \"" + supplier.getName() + "\" was deleted.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/suppliers";
    }
}