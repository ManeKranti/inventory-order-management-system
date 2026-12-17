package com.inventory.management.controller.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.SupplierRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Shared set-up for the REST API tests: a MockMvc with Spring Security, HTTP Basic helpers
 * and some look-up helpers. Every test is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
abstract class AbstractApiTests {

    @Autowired
    protected WebApplicationContext context;
    @Autowired
    protected ProductRepository productRepository;
    @Autowired
    protected CategoryRepository categoryRepository;
    @Autowired
    protected SupplierRepository supplierRepository;
    @Autowired
    protected CustomerRepository customerRepository;
    @Autowired
    protected CustomerOrderRepository customerOrderRepository;
    @Autowired
    protected UserRepository userRepository;

    protected MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /** Logs in as ADMIN with HTTP Basic. */
    protected RequestPostProcessor admin() {
        return httpBasic("admin", "Admin@123");
    }

    /** Logs in as STAFF with HTTP Basic. */
    protected RequestPostProcessor staff() {
        return httpBasic("staff1", "Staff@123");
    }

    protected Long productId(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getId();
    }

    protected int quantityOf(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getQuantity();
    }

    protected Long categoryId(String name) {
        return categoryRepository.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    protected Long supplierId(String name) {
        return supplierRepository.findAllByOrderByNameAsc().stream()
                .filter(supplier -> supplier.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    protected Long customerId(String phone) {
        return customerRepository.findByPhone(phone).orElseThrow().getId();
    }

    protected Long orderId(String orderNumber) {
        return customerOrderRepository.findByOrderNumber(orderNumber).orElseThrow().getId();
    }
}