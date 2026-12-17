package com.inventory.management.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * Checks the product and category endpoints of the REST API.
 */
class ProductAndCategoryApiTests extends AbstractApiTests {

    private String productBody(String sku, String name, String purchasePrice, int quantity) {
        return """
                {"sku":"%s","name":"%s","description":"Created by an API test","categoryId":%d,
                 "purchasePrice":%s,"sellingPrice":150.00,"quantity":%d,"minStockLevel":2}
                """.formatted(sku, name, categoryId("Electronics"), purchasePrice, quantity);
    }

    // ---------- products: reading ----------

    @Test
    void productListIsPagedAndSorted() throws Exception {
        mockMvc.perform(get("/api/products").param("size", "5").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.totalElements").value(15))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.content[0].name").value("A4 Paper Ream 500 Sheets"));

        // A very large size is limited to 100
        mockMvc.perform(get("/api/products").param("size", "1000").with(admin()))
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void productSearchByKeywordAndCategory() throws Exception {
        mockMvc.perform(get("/api/products").param("keyword", "mouse").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].sku").value("CMP-001"));

        mockMvc.perform(get("/api/products").param("categoryId", String.valueOf(categoryId("Electronics")))
                        .with(staff()))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void productCanBeReadByIdAndErrorsAreJson() throws Exception {
        mockMvc.perform(get("/api/products/" + productId("ELC-001")).with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("ELC-001"))
                .andExpect(jsonPath("$.name").value("LED Monitor 22 inch"))
                .andExpect(jsonPath("$.categoryName").value("Electronics"))
                .andExpect(jsonPath("$.supplierName").value("TechSource Distributors"))
                .andExpect(jsonPath("$.quantity").value(38))
                .andExpect(jsonPath("$.lowStock").value(false));

        mockMvc.perform(get("/api/products/999999").with(staff()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Product not found with id 999999"));

        mockMvc.perform(get("/api/products/abc").with(staff()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void productHistoryIsReturnedNewestFirst() throws Exception {
        Long id = productId("MOB-003");

        mockMvc.perform(get("/api/products/" + id + "/history").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].transactionType").value("ORDER_CANCEL"))
                .andExpect(jsonPath("$[0].orderNumber").value("ORD-20261201-002"))
                .andExpect(jsonPath("$[0].quantityAfter").value(19));

        mockMvc.perform(get("/api/products/" + id + "/history").param("limit", "2").with(staff()))
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ---------- products: changing ----------

    @Test
    void adminCanCreateProduct() throws Exception {
        mockMvc.perform(post("/api/products").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("api-001", "API Product", "100.00", 5)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.sku").value("API-001"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.active").value(true));

        assertTrue(productRepository.existsBySku("API-001"));

        // The opening stock was written to the stock history
        Long id = productId("API-001");
        mockMvc.perform(get("/api/products/" + id + "/history").with(admin()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].transactionType").value("STOCK_IN"))
                .andExpect(jsonPath("$[0].reason").value("Opening stock"));
    }

    @Test
    void invalidProductGivesFieldErrors() throws Exception {
        // No purchase price and an empty name
        String body = """
                {"sku":"API-002","name":"","categoryId":%d,"sellingPrice":150.00,"quantity":1,"minStockLevel":2}
                """.formatted(categoryId("Electronics"));

        mockMvc.perform(post("/api/products").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.purchasePrice").exists());

        assertEquals(false, productRepository.existsBySku("API-002"));
    }

    @Test
    void duplicateSkuGivesConflict() throws Exception {
        mockMvc.perform(post("/api/products").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("elc-001", "Duplicate Product", "100.00", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("SKU \"ELC-001\" already exists"));
    }

    @Test
    void malformedJsonGivesBadRequest() throws Exception {
        mockMvc.perform(post("/api/products").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{ this is not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void adminCanUpdateProductWithoutChangingStock() throws Exception {
        Long id = productId("ELC-001");

        mockMvc.perform(put("/api/products/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("ELC-001", "LED Monitor API Updated", "6800.00", 999)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("LED Monitor API Updated"))
                .andExpect(jsonPath("$.quantity").value(38));

        assertEquals(38, quantityOf("ELC-001"));
    }

    @Test
    void deleteHidesProductThatHasHistory() throws Exception {
        Long id = productId("ELC-001");

        mockMvc.perform(delete("/api/products/" + id).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permanentlyDeleted").value(false))
                .andExpect(jsonPath("$.message").exists());

        mockMvc.perform(get("/api/products/" + id).with(admin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteErasesProductWithoutHistory() throws Exception {
        mockMvc.perform(post("/api/products").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("API-DEL", "Short Lived Product", "100.00", 0)))
                .andExpect(status().isCreated());
        Long id = productId("API-DEL");

        mockMvc.perform(delete("/api/products/" + id).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permanentlyDeleted").value(true));

        assertEquals(false, productRepository.existsBySku("API-DEL"));
    }

    // ---------- categories ----------

    @Test
    void categoriesCanBeListedAndRead() throws Exception {
        mockMvc.perform(get("/api/categories").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].name").value("Computer Accessories"))
                .andExpect(jsonPath("$[0].productCount").value(3));

        mockMvc.perform(get("/api/categories/" + categoryId("Furniture")).with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Furniture"))
                .andExpect(jsonPath("$.productCount").value(2));
    }

    @Test
    void adminCanCreateUpdateAndDeleteCategory() throws Exception {
        mockMvc.perform(post("/api/categories").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  API Category  \",\"description\":\"Created by an API test\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("API Category"));

        Long id = categoryId("API Category");

        mockMvc.perform(put("/api/categories/" + id).with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"API Category Renamed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("API Category Renamed"));

        mockMvc.perform(delete("/api/categories/" + id).with(admin()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/categories/" + id).with(admin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void categoryRulesGiveConflictAndUnprocessable() throws Exception {
        // Duplicate name (ignoring upper and lower case)
        mockMvc.perform(post("/api/categories").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"electronics\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Empty name
        mockMvc.perform(post("/api/categories").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        // A category with products cannot be deleted
        mockMvc.perform(delete("/api/categories/" + categoryId("Electronics")).with(admin()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));

        assertTrue(categoryRepository.existsByNameIgnoreCase("Electronics"));
    }
}