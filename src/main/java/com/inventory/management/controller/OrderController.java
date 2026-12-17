package com.inventory.management.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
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

import com.inventory.management.dto.OrderDetailResponse;
import com.inventory.management.dto.OrderItemRequest;
import com.inventory.management.dto.OrderRequest;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.OrderService;

import jakarta.validation.Valid;

/**
 * Web pages for orders. ADMIN and STAFF can use them.
 * Who may cancel which order is decided in OrderService.
 */
@Controller
@RequestMapping("/orders")
public class OrderController {

    private static final int PAGE_SIZE = 10;

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ---------- list and details ----------

    @GetMapping
    public String list(@RequestParam(name = "keyword", required = false) String keyword,
                       @RequestParam(name = "status", required = false) OrderStatus status,
                       @RequestParam(name = "from", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(name = "to", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(name = "page", defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("orders", orderService.search(keyword, status, from, to, page, PAGE_SIZE));
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "orders/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Model model) {
        model.addAttribute("order", orderService.findById(id));
        return "orders/detail";
    }

    // ---------- create ----------

    @GetMapping("/new")
    public String newForm(@RequestParam(name = "customerId", required = false) Long customerId, Model model) {
        OrderRequest form = new OrderRequest();
        form.setCustomerId(customerId);
        model.addAttribute("orderForm", form);
        populateFormModel(model, form);
        return "orders/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("orderForm") OrderRequest form,
                         BindingResult bindingResult,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                OrderDetailResponse created = orderService.create(form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Order " + created.getOrderNumber() + " was created and the stock was updated.");
                return "redirect:/orders/" + created.getId();
            } catch (BusinessRuleException ex) {
                if ("discountAmount".equals(ex.getField())) {
                    bindingResult.rejectValue("discountAmount", "order", ex.getMessage());
                } else {
                    bindingResult.reject("order", ex.getMessage());
                }
            }
        }
        populateFormModel(model, form);
        return "orders/form";
    }

    // ---------- status and cancel ----------

    @PostMapping("/{id}/status")
    public String updateStatus(@PathVariable("id") Long id,
                               @RequestParam("status") OrderStatus status,
                               RedirectAttributes redirectAttributes) {
        try {
            OrderDetailResponse updated = orderService.updateStatus(id, status);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Order " + updated.getOrderNumber() + " is now " + updated.getStatus() + ".");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/orders/" + id;
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable("id") Long id,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         RedirectAttributes redirectAttributes) {
        try {
            OrderDetailResponse cancelled = orderService.cancel(id, currentUser.getId());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Order " + cancelled.getOrderNumber() + " was cancelled and the stock was restored.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/orders/" + id;
    }

    // ---------- private helpers ----------

    /** Adds the drop-down lists, and makes sure the form shows at least one product row. */
    private void populateFormModel(Model model, OrderRequest form) {
        if (form.getItems().isEmpty()) {
            form.getItems().add(new OrderItemRequest());
        }
        model.addAttribute("customers", orderService.getCustomerOptions());
        model.addAttribute("products", orderService.getProductOptions());
    }
}