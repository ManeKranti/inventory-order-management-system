package com.inventory.management.controller;

import org.springframework.data.domain.Page;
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

import com.inventory.management.dto.ProductRequest;
import com.inventory.management.dto.ProductResponse;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.CategoryService;
import com.inventory.management.service.ProductService;

import jakarta.validation.Valid;

/**
 * Web pages for products. ADMIN and STAFF can view and search.
 * Only ADMIN can add, edit and delete (see SecurityConfig).
 */
@Controller
@RequestMapping("/products")
public class ProductController {

    private static final int PAGE_SIZE = 10;

    private final ProductService productService;
    private final CategoryService categoryService;

    public ProductController(ProductService productService, CategoryService categoryService) {
        this.productService = productService;
        this.categoryService = categoryService;
    }

    @GetMapping
    public String list(@RequestParam(name = "keyword", required = false) String keyword,
                       @RequestParam(name = "categoryId", required = false) Long categoryId,
                       @RequestParam(name = "page", defaultValue = "0") int page,
                       Model model) {
        Page<ProductResponse> products = productService.search(keyword, categoryId, page, PAGE_SIZE);
        model.addAttribute("products", products);
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("keyword", keyword);
        model.addAttribute("categoryId", categoryId);
        return "products/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Model model) {
        model.addAttribute("product", productService.findById(id));
        model.addAttribute("history", productService.getRecentHistory(id, 10));
        return "products/detail";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("productForm", new ProductRequest());
        populateFormModel(model, false, null);
        return "products/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("productForm") ProductRequest form,
                         BindingResult bindingResult,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                ProductResponse created = productService.create(form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Product \"" + created.getName() + "\" was added successfully.");
                return "redirect:/products";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("sku", "duplicate", ex.getMessage());
            }
        }
        populateFormModel(model, false, null);
        return "products/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") Long id, Model model) {
        model.addAttribute("productForm", productService.getRequestForEdit(id));
        populateFormModel(model, true, id);
        return "products/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") Long id,
                         @Valid @ModelAttribute("productForm") ProductRequest form,
                         BindingResult bindingResult,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                ProductResponse updated = productService.update(id, form);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Product \"" + updated.getName() + "\" was updated successfully.");
                return "redirect:/products";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("sku", "duplicate", ex.getMessage());
            }
        }
        populateFormModel(model, true, id);
        return "products/form";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        ProductResponse product = productService.findById(id);
        boolean erased = productService.delete(id);
        if (erased) {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Product \"" + product.getName() + "\" was deleted.");
        } else {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Product \"" + product.getName() + "\" has stock or order history, so it was removed "
                            + "from the product list but kept in the records.");
        }
        return "redirect:/products";
    }

    /** Adds what the product form needs to show its drop-down lists and texts. */
    private void populateFormModel(Model model, boolean editMode, Long productId) {
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("suppliers", productService.getSupplierOptions());
        model.addAttribute("editMode", editMode);
        if (editMode) {
            model.addAttribute("productId", productId);
            model.addAttribute("currentQuantity", productService.findById(productId).getQuantity());
        }
    }
}