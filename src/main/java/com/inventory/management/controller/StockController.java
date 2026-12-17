package com.inventory.management.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.inventory.management.dto.StockAdjustmentRequest;
import com.inventory.management.dto.StockMovementRequest;
import com.inventory.management.dto.StockTransactionResponse;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.StockService;

import jakarta.validation.Valid;

/**
 * Web pages for stock. The low-stock page is open to ADMIN and STAFF.
 * Everything else is ADMIN only (see SecurityConfig).
 */
@Controller
@RequestMapping("/stock")
public class StockController {

    private static final int PAGE_SIZE = 15;

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    // ---------- overview, low stock and history ----------

    @GetMapping
    public String overview(Model model) {
        model.addAttribute("summary", stockService.getSummary());
        model.addAttribute("recentTransactions",
                stockService.searchHistory(null, null, null, null, 0, 10).getContent());
        return "stock/overview";
    }

    @GetMapping("/low")
    public String lowStock(Model model) {
        model.addAttribute("lowStockProducts", stockService.getLowStockProducts());
        return "stock/low";
    }

    @GetMapping("/history")
    public String history(@RequestParam(name = "keyword", required = false) String keyword,
                          @RequestParam(name = "type", required = false) TransactionType type,
                          @RequestParam(name = "from", required = false)
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(name = "to", required = false)
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          @RequestParam(name = "page", defaultValue = "0") int page,
                          Model model) {
        model.addAttribute("transactions", stockService.searchHistory(keyword, type, from, to, page, PAGE_SIZE));
        model.addAttribute("transactionTypes", TransactionType.values());
        model.addAttribute("keyword", keyword);
        model.addAttribute("type", type);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "stock/history";
    }

    // ---------- stock in ----------

    @GetMapping("/in")
    public String stockInForm(@RequestParam(name = "productId", required = false) Long productId, Model model) {
        StockMovementRequest form = new StockMovementRequest();
        form.setProductId(productId);
        model.addAttribute("stockForm", form);
        populateMovementModel(model, "in");
        return "stock/form";
    }

    @PostMapping("/in")
    public String stockIn(@Valid @ModelAttribute("stockForm") StockMovementRequest form,
                          BindingResult bindingResult,
                          @AuthenticationPrincipal CustomUserDetails currentUser,
                          RedirectAttributes redirectAttributes,
                          Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                StockTransactionResponse result = stockService.stockIn(form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Added " + form.getQuantity() + " unit(s) to " + result.getProductSku()
                                + " (" + result.getProductName() + "). New quantity: "
                                + result.getQuantityAfter() + ".");
                return "redirect:/stock";
            } catch (BusinessRuleException ex) {
                addBusinessError(bindingResult, ex);
            }
        }
        populateMovementModel(model, "in");
        return "stock/form";
    }

    // ---------- stock out ----------

    @GetMapping("/out")
    public String stockOutForm(@RequestParam(name = "productId", required = false) Long productId, Model model) {
        StockMovementRequest form = new StockMovementRequest();
        form.setProductId(productId);
        model.addAttribute("stockForm", form);
        populateMovementModel(model, "out");
        return "stock/form";
    }

    @PostMapping("/out")
    public String stockOut(@Valid @ModelAttribute("stockForm") StockMovementRequest form,
                           BindingResult bindingResult,
                           @AuthenticationPrincipal CustomUserDetails currentUser,
                           RedirectAttributes redirectAttributes,
                           Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                StockTransactionResponse result = stockService.stockOut(form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Removed " + form.getQuantity() + " unit(s) from " + result.getProductSku()
                                + " (" + result.getProductName() + "). New quantity: "
                                + result.getQuantityAfter() + ".");
                return "redirect:/stock";
            } catch (BusinessRuleException ex) {
                addBusinessError(bindingResult, ex);
            }
        }
        populateMovementModel(model, "out");
        return "stock/form";
    }

    // ---------- adjustment ----------

    @GetMapping("/adjust")
    public String adjustForm(@RequestParam(name = "productId", required = false) Long productId, Model model) {
        StockAdjustmentRequest form = new StockAdjustmentRequest();
        form.setProductId(productId);
        model.addAttribute("stockForm", form);
        populateAdjustModel(model);
        return "stock/adjust";
    }

    @PostMapping("/adjust")
    public String adjust(@Valid @ModelAttribute("stockForm") StockAdjustmentRequest form,
                         BindingResult bindingResult,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         RedirectAttributes redirectAttributes,
                         Model model) {
        if (!bindingResult.hasErrors()) {
            try {
                StockTransactionResponse result = stockService.adjust(form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Stock of " + result.getProductSku() + " (" + result.getProductName()
                                + ") was adjusted from " + result.getQuantityBefore()
                                + " to " + result.getQuantityAfter() + ".");
                return "redirect:/stock";
            } catch (BusinessRuleException ex) {
                addBusinessError(bindingResult, ex);
            }
        }
        populateAdjustModel(model);
        return "stock/adjust";
    }

    // ---------- private helpers ----------

    /** Shows a business-rule message next to its field, or at the top of the form if it has no field. */
    private void addBusinessError(BindingResult bindingResult, BusinessRuleException ex) {
        if (ex.getField() != null) {
            bindingResult.rejectValue(ex.getField(), "stock", ex.getMessage());
        } else {
            bindingResult.reject("stock", ex.getMessage());
        }
    }

    private void populateMovementModel(Model model, String operation) {
        model.addAttribute("products", stockService.getProductOptions());
        model.addAttribute("operation", operation);
    }

    private void populateAdjustModel(Model model) {
        model.addAttribute("products", stockService.getProductOptions());
    }
}