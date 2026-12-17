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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.entity.Supplier;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.SupplierRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks the supplier and customer pages: who may open them, validation and the main actions.
 * Every test is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class SupplierAndCustomerWebTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private SupplierRepository supplierRepository;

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

    private Long customerId(String phone) {
        return customerRepository.findByPhone(phone).orElseThrow().getId();
    }

    private Long supplierId(String name) {
        return supplierRepository.findAllByOrderByNameAsc().stream()
                .filter(supplier -> supplier.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    // ---------- anonymous and STAFF: customers ----------

    @Test
    void anonymousVisitorIsSentToLogin() throws Exception {
        mockMvc.perform(get("/customers"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void staffCanOpenCustomerPages() throws Exception {
        Long id = customerId("9876500011");

        mockMvc.perform(get("/customers").with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("customers/list"))
                .andExpect(model().attributeExists("customers"));

        mockMvc.perform(get("/customers/" + id).with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("customers/detail"))
                .andExpect(model().attributeExists("customer", "history"));

        mockMvc.perform(get("/customers/new").with(staffUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("customers/form"))
                .andExpect(model().attribute("editMode", false));
    }

    @Test
    void staffCanSearchCustomers() throws Exception {
        MvcResult result = mockMvc.perform(get("/customers").param("keyword", "pune").with(staffUser()))
                .andExpect(status().isOk())
                .andReturn();

        Page<?> page = (Page<?>) result.getModelAndView().getModel().get("customers");
        assertEquals(3, page.getTotalElements());
    }

    @Test
    void staffCanRegisterCustomer() throws Exception {
        mockMvc.perform(post("/customers").with(csrf()).with(staffUser())
                        .param("name", "Web Customer")
                        .param("phone", "98765 43288")
                        .param("email", "")
                        .param("city", "Pune")
                        .param("address", "Created by a web test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/customers"))
                .andExpect(flash().attributeExists("successMessage"));

        assertTrue(customerRepository.existsByPhone("9876543288"));
    }

    @Test
    void invalidCustomerFormShowsErrors() throws Exception {
        mockMvc.perform(post("/customers").with(csrf()).with(staffUser())
                        .param("name", "")
                        .param("phone", "123")
                        .param("email", "not-an-email"))
                .andExpect(status().isOk())
                .andExpect(view().name("customers/form"))
                .andExpect(model().attributeHasFieldErrors("customerForm", "name", "phone", "email"));
    }

    @Test
    void duplicateCustomerPhoneShowsErrorOnTheForm() throws Exception {
        mockMvc.perform(post("/customers").with(csrf()).with(staffUser())
                        .param("name", "Copy Customer")
                        .param("phone", "9876500011"))
                .andExpect(status().isOk())
                .andExpect(view().name("customers/form"))
                .andExpect(model().attributeHasFieldErrors("customerForm", "phone"));
    }

    @Test
    void staffCannotEditCustomersOrUseSupplierPages() throws Exception {
        Long id = customerId("9876500011");

        mockMvc.perform(get("/customers/" + id + "/edit").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/customers/" + id).with(csrf()).with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/suppliers").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(get("/suppliers/new").with(staffUser())).andExpect(status().isForbidden());
        mockMvc.perform(post("/suppliers").with(csrf()).with(staffUser())).andExpect(status().isForbidden());
    }

    // ---------- ADMIN: customers ----------

    @Test
    void adminCanEditCustomer() throws Exception {
        Long id = customerId("9876500011");

        mockMvc.perform(get("/customers/" + id + "/edit").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("customers/form"))
                .andExpect(model().attribute("editMode", true));

        mockMvc.perform(post("/customers/" + id).with(csrf()).with(adminUser())
                        .param("name", "Amit Verma Updated")
                        .param("phone", "9876500011")
                        .param("email", "amit.verma@example.com")
                        .param("city", "Pune"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/customers"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals("Amit Verma Updated", customerRepository.findById(id).orElseThrow().getName());
    }

    // ---------- ADMIN: suppliers ----------

    @Test
    void adminCanOpenSupplierPages() throws Exception {
        Long id = supplierId("TechSource Distributors");

        mockMvc.perform(get("/suppliers").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("suppliers/list"));

        mockMvc.perform(get("/suppliers/" + id).with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("suppliers/detail"))
                .andExpect(model().attributeExists("supplier", "products"));

        mockMvc.perform(get("/suppliers/new").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(view().name("suppliers/form"));

        mockMvc.perform(get("/suppliers/" + id + "/edit").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editMode", true));
    }

    @Test
    void adminCanCreateSupplier() throws Exception {
        long before = supplierRepository.count();

        mockMvc.perform(post("/suppliers").with(csrf()).with(adminUser())
                        .param("name", "Web Supplier")
                        .param("contactPerson", "Web Person")
                        .param("phone", "98220 00095")
                        .param("email", "web@supplier.example.com")
                        .param("city", "Pune"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/suppliers"))
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(before + 1, supplierRepository.count());
    }

    @Test
    void invalidSupplierFormShowsErrors() throws Exception {
        mockMvc.perform(post("/suppliers").with(csrf()).with(adminUser())
                        .param("name", "")
                        .param("phone", "abc")
                        .param("email", "x"))
                .andExpect(status().isOk())
                .andExpect(view().name("suppliers/form"))
                .andExpect(model().attributeHasFieldErrors("supplierForm", "name", "phone", "email"));
    }

    @Test
    void duplicateSupplierEmailShowsErrorOnTheForm() throws Exception {
        mockMvc.perform(post("/suppliers").with(csrf()).with(adminUser())
                        .param("name", "Copy Supplier")
                        .param("phone", "9822000094")
                        .param("email", "sales@techsource.example.com"))
                .andExpect(status().isOk())
                .andExpect(view().name("suppliers/form"))
                .andExpect(model().attributeHasFieldErrors("supplierForm", "email"));
    }

    @Test
    void supplierWithProductsCannotBeDeleted() throws Exception {
        Long id = supplierId("TechSource Distributors");

        mockMvc.perform(post("/suppliers/" + id + "/delete").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/suppliers"))
                .andExpect(flash().attributeExists("errorMessage"));

        assertTrue(supplierRepository.existsById(id));
    }

    @Test
    void unusedSupplierCanBeDeleted() throws Exception {
        Supplier supplier = new Supplier();
        supplier.setName("Empty Supplier");
        supplier.setPhone("9822000093");
        Long id = supplierRepository.save(supplier).getId();

        mockMvc.perform(post("/suppliers/" + id + "/delete").with(csrf()).with(adminUser()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/suppliers"))
                .andExpect(flash().attributeExists("successMessage"));

        assertFalse(supplierRepository.existsById(id));
    }

    // ---------- other checks ----------

    @Test
    void unknownCustomerOrSupplierShowsNotFoundPage() throws Exception {
        mockMvc.perform(get("/customers/999999").with(adminUser()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));

        mockMvc.perform(get("/suppliers/999999").with(adminUser()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/404"));
    }

    @Test
    void customerFormWithoutCsrfTokenIsBlocked() throws Exception {
        mockMvc.perform(post("/customers").with(staffUser())
                        .param("name", "No Token")
                        .param("phone", "9876543277"))
                .andExpect(status().isForbidden());

        assertFalse(customerRepository.existsByPhone("9876543277"));
    }
}