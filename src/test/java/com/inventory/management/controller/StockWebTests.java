package com.inventory.management.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.data.domain.Page;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.dto.StockMovementRequest;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks the stock pages: who may open them, validation and the main actions.
 * Every test is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class StockWebTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;
    @Autowired
    private ProductRepository productRepository;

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

    private Long productId(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getId();
    }

    private int quantityOf(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getQuantity();
    }

    // ---------- anonymous and STAFF ----------

    @Test
    void anonymousVisitorIsSentToLogin() throws Exception {
        mockMvc.perform(get("/stock/low"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void staffCanOnlyOpenTheLowStockPage() throws Exception {
        mockMvc.perform(get("/stock/low").with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/low"))
                .andExpect(model().attributeExists("lowStockProducts"));

        mockMvc.perform(get("/stock").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/stock/history").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/stock/in").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/stock/out").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/stock/adjust").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/stock/in").with(csrf()).with(staffUser())
                        .param("productId", String.valueOf(productId("ELC-001")))
                        .param("quantity", "5"))
                .andExpect(status().isForbidden());

        assertEquals(38, quantityOf("ELC-001"));
    }

    // ---------- ADMIN: pages ----------

    @Test
    void adminCanOpenAllStockPages() throws Exception {
        mockMvc.perform(get("/stock").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/overview"))
                .andExpect(model().attributeExists("summary", "recentTransactions"));

        mockMvc.perform(get("/stock/history").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/history"));

        mockMvc.perform(get("/stock/in").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/form"))
                .andExpect(model().attribute("operation", "in"));

        mockMvc.perform(get("/stock/out").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/form"))
                .andExpect(model().attribute("operation", "out"));

        mockMvc.perform(get("/stock/adjust").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/adjust"));
    }

    @Test
    void formCanPreselectAProduct() throws Exception {
        Long id = productId("ELC-001");

        MvcResult result = mockMvc.perform(get("/stock/in").param("productId", String.valueOf(id)).with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();

        StockMovementRequest form = (StockMovementRequest) result.getModelAndView().getModel().get("stockForm");
        assertEquals(id, form.getProductId());
    }

    // ---------- ADMIN: stock operations ----------

    @Test
    void adminStockInSucceeds() throws Exception {
        mockMvc.perform(post("/stock/in").with(csrf()).with(adminUser())
                        .param("productId", String.valueOf(productId("ELC-001")))
                        .param("quantity", "10")
                        .param("reason", "Purchase from supplier"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/stock"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(48, quantityOf("ELC-001"));
    }

    @Test
    void adminStockOutSucceeds() throws Exception {
        mockMvc.perform(post("/stock/out").with(csrf()).with(adminUser())
                        .param("productId", String.valueOf(productId("ELC-001")))
                        .param("quantity", "8")
                        .param("reason", "Damaged in storage"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/stock"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(30, quantityOf("ELC-001"));
    }

    @Test
    void insufficientStockShowsErrorOnTheForm() throws Exception {
        mockMvc.perform(post("/stock/out").with(csrf()).with(adminUser())
                        .param("productId", String.valueOf(productId("ELC-001")))
                        .param("quantity", "999")
                        .param("reason", "Too many"))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/form"))
                .andExpect(model().attributeHasFieldErrors("stockForm", "quantity"));

        assertEquals(38, quantityOf("ELC-001"));
    }

    @Test
    void stockOutWithoutReasonShowsError() throws Exception {
        mockMvc.perform(post("/stock/out").with(csrf()).with(adminUser())
                        .param("productId", String.valueOf(productId("ELC-001")))
                        .param("quantity", "1")
                        .param("reason", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/form"))
                .andExpect(model().attributeHasFieldErrors("stockForm", "reason"));

        assertEquals(38, quantityOf("ELC-001"));
    }

    @Test
    void invalidStockFormShowsErrors() throws Exception {
        mockMvc.perform(post("/stock/in").with(csrf()).with(adminUser())
                        .param("quantity", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/form"))
                .andExpect(model().attributeHasFieldErrors("stockForm", "productId", "quantity"));
    }

    @Test
    void adminAdjustmentSucceedsAndSameQuantityIsRejected() throws Exception {
        Long id = productId("ELC-001");

        mockMvc.perform(post("/stock/adjust").with(csrf()).with(adminUser())
                        .param("productId", String.valueOf(id))
                        .param("newQuantity", "30")
                        .param("reason", "Physical count"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/stock"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(30, quantityOf("ELC-001"));

        mockMvc.perform(post("/stock/adjust").with(csrf()).with(adminUser())
                        .param("productId", String.valueOf(id))
                        .param("newQuantity", "30")
                        .param("reason", "No change"))
                .andExpect(status().isOk())
                .andExpect(view().name("stock/adjust"))
                .andExpect(model().attributeHasFieldErrors("stockForm", "newQuantity"));
    }

    // ---------- ADMIN: history, 404 and CSRF ----------

    @Test
    void historyPageFiltersWork() throws Exception {
        MvcResult byType = mockMvc.perform(get("/stock/history").param("type", "ORDER_SALE").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(14, ((Page<?>) byType.getModelAndView().getModel().get("transactions")).getTotalElements());

        MvcResult byKeyword = mockMvc.perform(get("/stock/history").param("keyword", "mob-003").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(4, ((Page<?>) byKeyword.getModelAndView().getModel().get("transactions")).getTotalElements());

        MvcResult byDate = mockMvc.perform(get("/stock/history")
                        .param("from", "2026-12-01").param("to", "2026-12-01").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(7, ((Page<?>) byDate.getModelAndView().getModel().get("transactions")).getTotalElements());

        MvcResult blankFilters = mockMvc.perform(get("/stock/history")
                        .param("keyword", "").param("type", "").param("from", "").param("to", "").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(34, ((Page<?>) blankFilters.getModelAndView().getModel().get("transactions")).getTotalElements());
    }

    @Test
    void unknownProductShowsNotFoundPage() throws Exception {
        mockMvc.perform(post("/stock/in").with(csrf()).with(adminUser())
                        .param("productId", "999999")
                        .param("quantity", "5"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));
    }

    @Test
    void stockFormWithoutCsrfTokenIsBlocked() throws Exception {
        mockMvc.perform(post("/stock/in").with(adminUser())
                        .param("productId", String.valueOf(productId("ELC-001")))
                        .param("quantity", "5"))
                .andExpect(status().isForbidden());

        assertEquals(38, quantityOf("ELC-001"));
    }
}