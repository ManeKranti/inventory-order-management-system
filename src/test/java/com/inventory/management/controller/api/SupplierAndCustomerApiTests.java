package com.inventory.management.controller.api;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Checks the supplier and customer endpoints of the REST API.
 */
class SupplierAndCustomerApiTests extends AbstractApiTests {

    // ---------- suppliers ----------

    @Test
    void supplierListSearchAndProducts() throws Exception {
        mockMvc.perform(get("/api/suppliers").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].name").value("Global Gadgets Pvt Ltd"));

        mockMvc.perform(get("/api/suppliers").param("keyword", "tech").with(admin()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].productCount").value(4));

        Long id = supplierId("TechSource Distributors");

        mockMvc.perform(get("/api/suppliers/" + id).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Pune"));

        mockMvc.perform(get("/api/suppliers/" + id + "/products").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].name").value("LED Monitor 22 inch"));
    }

    @Test
    void adminCanCreateAndUpdateSupplier() throws Exception {
        mockMvc.perform(post("/api/suppliers").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"API Supplier","contactPerson":"API Person","phone":"98220 00090",
                                 "email":"api@supplier.example.com","city":"Pune"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.phone").value("9822000090"))
                .andExpect(jsonPath("$.productCount").value(0));

        Long id = supplierId("API Supplier");

        mockMvc.perform(put("/api/suppliers/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"API Supplier Renamed","phone":"9822000090",
                                 "email":"api@supplier.example.com","city":"Mumbai"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("API Supplier Renamed"))
                .andExpect(jsonPath("$.city").value("Mumbai"));
    }

    @Test
    void invalidAndDuplicateSupplierGiveErrors() throws Exception {
        mockMvc.perform(post("/api/suppliers").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"phone\":\"abc\",\"email\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        mockMvc.perform(post("/api/suppliers").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Copy Supplier\",\"phone\":\"9822000089\","
                                + "\"email\":\"SALES@TECHSOURCE.EXAMPLE.COM\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void supplierDeleteRules() throws Exception {
        // A supplier with active products cannot be deleted
        mockMvc.perform(delete("/api/suppliers/" + supplierId("TechSource Distributors")).with(admin()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));

        // A supplier without products can be deleted
        mockMvc.perform(post("/api/suppliers").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Temporary Supplier\",\"phone\":\"9822000088\"}"))
                .andExpect(status().isCreated());
        Long id = supplierId("Temporary Supplier");

        mockMvc.perform(delete("/api/suppliers/" + id).with(admin()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/suppliers/" + id).with(admin()))
                .andExpect(status().isNotFound());
    }

    // ---------- customers ----------

    @Test
    void customerListSearchAndRead() throws Exception {
        mockMvc.perform(get("/api/customers").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(8))
                .andExpect(jsonPath("$.content[0].name").value("Amit Verma"));

        mockMvc.perform(get("/api/customers").param("keyword", "pune").with(staff()))
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/customers/" + customerId("9876500013")).with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Rohan Mehta"))
                .andExpect(jsonPath("$.city").value("Mumbai"));

        mockMvc.perform(get("/api/customers/999999").with(staff()))
                .andExpect(status().isNotFound());
    }

    @Test
    void customerOrderHistory() throws Exception {
        mockMvc.perform(get("/api/customers/" + customerId("9876500011") + "/orders").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(1))
                .andExpect(jsonPath("$.totalSpent").value(18195.0))
                .andExpect(jsonPath("$.orders[0].orderNumber").value("ORD-20261118-001"))
                .andExpect(jsonPath("$.orders[0].status").value("DELIVERED"));

        // Neha's only order is cancelled, so nothing counts as spent
        mockMvc.perform(get("/api/customers/" + customerId("9876500016") + "/orders").with(staff()))
                .andExpect(jsonPath("$.totalOrders").value(1))
                .andExpect(jsonPath("$.totalSpent").value(0));
    }

    @Test
    void staffCanRegisterCustomer() throws Exception {
        mockMvc.perform(post("/api/customers").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"API Customer\",\"phone\":\"98765 43288\",\"city\":\"Pune\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.phone").value("9876543288"))
                .andExpect(jsonPath("$.email").doesNotExist());

        assertTrue(customerRepository.existsByPhone("9876543288"));
    }

    @Test
    void invalidAndDuplicateCustomerGiveErrors() throws Exception {
        mockMvc.perform(post("/api/customers").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"phone\":\"123\",\"email\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        mockMvc.perform(post("/api/customers").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Copy Customer\",\"phone\":\"9876500011\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fieldErrors.phone").exists());
    }

    @Test
    void onlyAdminCanUpdateCustomer() throws Exception {
        Long id = customerId("9876500011");
        String body = "{\"name\":\"Amit Verma Updated\",\"phone\":\"9876500011\","
                + "\"email\":\"amit.verma@example.com\",\"city\":\"Pune\"}";

        mockMvc.perform(put("/api/customers/" + id).with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/customers/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Amit Verma Updated"));
    }
}