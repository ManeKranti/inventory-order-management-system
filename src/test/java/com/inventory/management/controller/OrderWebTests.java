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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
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

import com.inventory.management.dto.OrderRequest;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks the order pages: who may open them, validation and the main actions.
 * Every test is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class OrderWebTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private CustomerOrderRepository customerOrderRepository;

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

    private Long customerId() {
        return customerRepository.findByPhone("9876500011").orElseThrow().getId();
    }

    private Long productId(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getId();
    }

    private int quantityOf(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getQuantity();
    }

    private Long orderId(String orderNumber) {
        return customerOrderRepository.findByOrderNumber(orderNumber).orElseThrow().getId();
    }

    private OrderStatus statusOf(String orderNumber) {
        return customerOrderRepository.findByOrderNumber(orderNumber).orElseThrow().getStatus();
    }

    // ---------- access and pages ----------

    @Test
    void anonymousVisitorIsSentToLogin() throws Exception {
        mockMvc.perform(get("/orders"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void staffAndAdminCanOpenOrderPages() throws Exception {
        Long id = orderId("ORD-20261118-001");

        for (RequestPostProcessor person : new RequestPostProcessor[] { staffUser(), adminUser() }) {
            mockMvc.perform(get("/orders").with(person))
                    .andExpect(status().isOk())
                    .andExpect(view().name("orders/list"))
                    .andExpect(model().attributeExists("orders", "statuses"));

            mockMvc.perform(get("/orders/new").with(person))
                    .andExpect(status().isOk())
                    .andExpect(view().name("orders/form"))
                    .andExpect(model().attributeExists("orderForm", "customers", "products"));

            mockMvc.perform(get("/orders/" + id).with(person))
                    .andExpect(status().isOk())
                    .andExpect(view().name("orders/detail"))
                    .andExpect(model().attributeExists("order"));
        }
    }

    @Test
    void orderListFiltersWork() throws Exception {
        MvcResult cancelled = mockMvc.perform(get("/orders").param("status", "CANCELLED").with(staffUser()))
                .andExpect(status().isOk()).andReturn();
        assertEquals(1, ((Page<?>) cancelled.getModelAndView().getModel().get("orders")).getTotalElements());

        MvcResult byKeyword = mockMvc.perform(get("/orders").param("keyword", "amit").with(staffUser()))
                .andExpect(status().isOk()).andReturn();
        assertEquals(1, ((Page<?>) byKeyword.getModelAndView().getModel().get("orders")).getTotalElements());

        MvcResult byDate = mockMvc.perform(get("/orders")
                        .param("from", "2026-12-01").param("to", "2026-12-01").with(staffUser()))
                .andExpect(status().isOk()).andReturn();
        assertEquals(2, ((Page<?>) byDate.getModelAndView().getModel().get("orders")).getTotalElements());

        MvcResult blank = mockMvc.perform(get("/orders")
                        .param("keyword", "").param("status", "").param("from", "").param("to", "").with(staffUser()))
                .andExpect(status().isOk()).andReturn();
        assertEquals(6, ((Page<?>) blank.getModelAndView().getModel().get("orders")).getTotalElements());
    }

    @Test
    void orderFormPreselectsTheCustomer() throws Exception {
        MvcResult result = mockMvc.perform(get("/orders/new")
                        .param("customerId", String.valueOf(customerId())).with(staffUser()))
                .andExpect(status().isOk())
                .andReturn();

        OrderRequest form = (OrderRequest) result.getModelAndView().getModel().get("orderForm");
        assertEquals(customerId(), form.getCustomerId());
        assertEquals(1, form.getItems().size());
    }

    // ---------- creating ----------

    @Test
    void staffCanCreateOrderWithSeveralProducts() throws Exception {
        mockMvc.perform(post("/orders").with(csrf()).with(staffUser())
                        .param("customerId", String.valueOf(customerId()))
                        .param("discountAmount", "100")
                        .param("notes", "Created by a web test")
                        .param("items[0].productId", String.valueOf(productId("ELC-001")))
                        .param("items[0].quantity", "2")
                        .param("items[1].productId", String.valueOf(productId("CMP-001")))
                        .param("items[1].quantity", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/orders/*"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(7, customerOrderRepository.count());
        assertEquals(36, quantityOf("ELC-001"));
        assertEquals(164, quantityOf("CMP-001"));
    }

    @Test
    void invalidOrderFormShowsErrors() throws Exception {
        // No customer and no product lines at all
        mockMvc.perform(post("/orders").with(csrf()).with(staffUser())
                        .param("discountAmount", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("orders/form"))
                .andExpect(model().attributeHasFieldErrors("orderForm", "customerId", "items"));

        // A line without a product and with quantity 0
        mockMvc.perform(post("/orders").with(csrf()).with(staffUser())
                        .param("customerId", String.valueOf(customerId()))
                        .param("items[0].productId", "")
                        .param("items[0].quantity", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("orders/form"))
                .andExpect(model().attributeHasFieldErrors("orderForm", "items[0].productId", "items[0].quantity"));

        assertEquals(6, customerOrderRepository.count());
    }

    @Test
    void insufficientStockShowsErrorAndSavesNothing() throws Exception {
        mockMvc.perform(post("/orders").with(csrf()).with(staffUser())
                        .param("customerId", String.valueOf(customerId()))
                        .param("items[0].productId", String.valueOf(productId("ELC-001")))
                        .param("items[0].quantity", "999"))
                .andExpect(status().isOk())
                .andExpect(view().name("orders/form"))
                .andExpect(model().attributeHasErrors("orderForm"));

        assertEquals(6, customerOrderRepository.count());
        assertEquals(38, quantityOf("ELC-001"));
    }

    @Test
    void discountTooHighShowsFieldError() throws Exception {
        mockMvc.perform(post("/orders").with(csrf()).with(staffUser())
                        .param("customerId", String.valueOf(customerId()))
                        .param("discountAmount", "999999")
                        .param("items[0].productId", String.valueOf(productId("ELC-002")))
                        .param("items[0].quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name("orders/form"))
                .andExpect(model().attributeHasFieldErrors("orderForm", "discountAmount"));

        assertEquals(6, customerOrderRepository.count());
        assertEquals(60, quantityOf("ELC-002"));
    }

    // ---------- status and cancel ----------

    @Test
    void staffMovesOrderStatusForwardStepByStep() throws Exception {
        Long id = orderId("ORD-20261201-001");
        assertEquals(OrderStatus.PENDING, statusOf("ORD-20261201-001"));

        mockMvc.perform(post("/orders/" + id + "/status").with(csrf()).with(staffUser())
                        .param("status", "CONFIRMED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/" + id))
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals(OrderStatus.CONFIRMED, statusOf("ORD-20261201-001"));

        // Skipping a step is refused with a message
        mockMvc.perform(post("/orders/" + id + "/status").with(csrf()).with(staffUser())
                        .param("status", "DELIVERED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        assertEquals(OrderStatus.CONFIRMED, statusOf("ORD-20261201-001"));

        mockMvc.perform(post("/orders/" + id + "/status").with(csrf()).with(staffUser())
                        .param("status", "SHIPPED"))
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals(OrderStatus.SHIPPED, statusOf("ORD-20261201-001"));
    }

    @Test
    void staffCancelsPendingOrderAndStockIsRestored() throws Exception {
        // Sample order ORD-20261201-001 is PENDING: 20 x OFF-001, 6 x OFF-002, 3 x OFF-003
        Long id = orderId("ORD-20261201-001");

        mockMvc.perform(post("/orders/" + id + "/cancel").with(csrf()).with(staffUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/" + id))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(OrderStatus.CANCELLED, statusOf("ORD-20261201-001"));
        assertEquals(295, quantityOf("OFF-001"));
        assertEquals(90, quantityOf("OFF-002"));
        assertEquals(8, quantityOf("OFF-003"));
    }

    @Test
    void staffCannotCancelConfirmedOrderButAdminCan() throws Exception {
        // Sample order ORD-20261130-001 is CONFIRMED: 2 x NET-001 and 5 x CMP-003
        Long id = orderId("ORD-20261130-001");

        mockMvc.perform(post("/orders/" + id + "/cancel").with(csrf()).with(staffUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        assertEquals(OrderStatus.CONFIRMED, statusOf("ORD-20261130-001"));
        assertEquals(28, quantityOf("NET-001"));

        mockMvc.perform(post("/orders/" + id + "/cancel").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals(OrderStatus.CANCELLED, statusOf("ORD-20261130-001"));
        assertEquals(30, quantityOf("NET-001"));
        assertEquals(150, quantityOf("CMP-003"));
    }

    // ---------- other checks ----------

    @Test
    void unknownOrderShowsNotFoundPage() throws Exception {
        mockMvc.perform(get("/orders/999999").with(staffUser()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));
    }

    @Test
    void orderFormWithoutCsrfTokenIsBlocked() throws Exception {
        mockMvc.perform(post("/orders").with(staffUser())
                        .param("customerId", String.valueOf(customerId()))
                        .param("items[0].productId", String.valueOf(productId("ELC-002")))
                        .param("items[0].quantity", "1"))
                .andExpect(status().isForbidden());

        assertEquals(6, customerOrderRepository.count());
        assertEquals(60, quantityOf("ELC-002"));
    }
}