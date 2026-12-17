package com.inventory.management.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.entity.Category;
import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks the product and category pages: who may open them, validation and the main actions.
 * Every test is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class ProductAndCategoryWebTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;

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

    private Long categoryId(String name) {
        return categoryRepository.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    /** Sends the product form as ADMIN to the given address. */
    private ResultActions postProduct(String url, String sku, String name, String purchasePrice) throws Exception {
        return mockMvc.perform(post(url).with(csrf()).with(adminUser())
                .param("sku", sku)
                .param("name", name)
                .param("description", "Created by a web test")
                .param("categoryId", String.valueOf(categoryId("Electronics")))
                .param("supplierId", "")
                .param("purchasePrice", purchasePrice)
                .param("sellingPrice", "150.00")
                .param("quantity", "7")
                .param("minStockLevel", "3"));
    }

    // ---------- anonymous and STAFF ----------

    @Test
    void anonymousVisitorIsSentToLogin() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void staffCanViewProductListAndDetails() throws Exception {
        mockMvc.perform(get("/products").with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("products/list"))
                .andExpect(model().attributeExists("products", "categories"));

        mockMvc.perform(get("/products/" + productId("ELC-001")).with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("products/detail"))
                .andExpect(model().attributeExists("product", "history"));
    }

    @Test
    void staffCanSearchAndFilterProducts() throws Exception {
        MvcResult byKeyword = mockMvc.perform(get("/products").param("keyword", "mouse").with(staffUser()))
                .andExpect(status().isOk())
                .andReturn();
        Page<?> keywordPage = (Page<?>) byKeyword.getModelAndView().getModel().get("products");
        assertEquals(1, keywordPage.getTotalElements());

        MvcResult byCategory = mockMvc.perform(
                        get("/products").param("categoryId", String.valueOf(categoryId("Electronics"))).with(staffUser()))
                .andExpect(status().isOk())
                .andReturn();
        Page<?> categoryPage = (Page<?>) byCategory.getModelAndView().getModel().get("products");
        assertEquals(3, categoryPage.getTotalElements());
    }

    @Test
    void staffCannotUseAdminPagesOrActions() throws Exception {
        Long id = productId("ELC-001");

        mockMvc.perform(get("/products/new").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/products/" + id + "/edit").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/products").with(csrf()).with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/products/" + id).with(csrf()).with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/products/" + id + "/delete").with(csrf()).with(staffUser()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/categories").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/categories").with(csrf()).with(staffUser())).andExpect(status().isForbidden());

        assertTrue(productRepository.findById(id).orElseThrow().isActive());
    }

    // ---------- ADMIN: pages ----------

    @Test
    void adminCanOpenTheForms() throws Exception {
        Long id = productId("ELC-001");

        mockMvc.perform(get("/products/new").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("products/form"))
                .andExpect(model().attribute("editMode", false));

        mockMvc.perform(get("/products/" + id + "/edit").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("products/form"))
                .andExpect(model().attribute("editMode", true));

        mockMvc.perform(get("/categories").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/list"));

        mockMvc.perform(get("/categories/new").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/form"));
    }

    @Test
    void unknownProductShowsNotFoundPage() throws Exception {
        mockMvc.perform(get("/products/999999").with(adminUser()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));
    }

    // ---------- ADMIN: products ----------

    @Test
    void adminCanCreateProduct() throws Exception {
        postProduct("/products", "web-001", "Web Test Product", "100.00")
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("successMessage"));

        assertTrue(productRepository.existsBySku("WEB-001"));
    }

    @Test
    void invalidProductFormShowsErrorsAndSavesNothing() throws Exception {
        postProduct("/products", "WEB-002", "", "-5")
                .andExpect(status().isOk())
                .andExpect(view().name("products/form"))
                .andExpect(model().attributeHasFieldErrors("productForm", "name", "purchasePrice"));

        assertFalse(productRepository.existsBySku("WEB-002"));
    }

    @Test
    void duplicateSkuShowsErrorOnTheForm() throws Exception {
        postProduct("/products", "elc-001", "Duplicate Product", "100.00")
                .andExpect(status().isOk())
                .andExpect(view().name("products/form"))
                .andExpect(model().attributeHasFieldErrors("productForm", "sku"));
    }

    @Test
    void adminCanEditProductWithoutChangingStock() throws Exception {
        Long id = productId("ELC-001");

        postProduct("/products/" + id, "ELC-001", "LED Monitor Updated", "6800.00")
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals("LED Monitor Updated", productRepository.findById(id).orElseThrow().getName());
        assertEquals(38, productRepository.findById(id).orElseThrow().getQuantity());
    }

    @Test
    void adminDeleteHidesProductThatHasHistory() throws Exception {
        Long id = productId("ELC-001");

        mockMvc.perform(post("/products/" + id + "/delete").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"))
                .andExpect(flash().attributeExists("successMessage"));

        assertFalse(productRepository.findById(id).orElseThrow().isActive());
    }

    @Test
    void productFormWithoutCsrfTokenIsBlocked() throws Exception {
        mockMvc.perform(post("/products").with(adminUser())
                        .param("sku", "WEB-003")
                        .param("name", "No Token"))
                .andExpect(status().isForbidden());

        assertFalse(productRepository.existsBySku("WEB-003"));
    }

    // ---------- ADMIN: categories ----------

    @Test
    void adminCanCreateCategory() throws Exception {
        mockMvc.perform(post("/categories").with(csrf()).with(adminUser())
                        .param("name", "Web Category")
                        .param("description", "Created by a web test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("successMessage"));

        assertTrue(categoryRepository.existsByNameIgnoreCase("Web Category"));
    }

    @Test
    void duplicateCategoryNameShowsErrorOnTheForm() throws Exception {
        mockMvc.perform(post("/categories").with(csrf()).with(adminUser())
                        .param("name", "electronics"))
                .andExpect(status().isOk())
                .andExpect(view().name("categories/form"))
                .andExpect(model().attributeHasFieldErrors("categoryForm", "name"));
    }

    @Test
    void categoryWithProductsCannotBeDeleted() throws Exception {
        Long id = categoryId("Electronics");

        mockMvc.perform(post("/categories/" + id + "/delete").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("errorMessage"));

        assertTrue(categoryRepository.existsById(id));
    }

    @Test
    void emptyCategoryCanBeDeleted() throws Exception {
        Long id = categoryRepository.save(new Category("Empty Category", null)).getId();

        mockMvc.perform(post("/categories/" + id + "/delete").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/categories"))
                .andExpect(flash().attributeExists("successMessage"));

        assertFalse(categoryRepository.existsById(id));
    }
}