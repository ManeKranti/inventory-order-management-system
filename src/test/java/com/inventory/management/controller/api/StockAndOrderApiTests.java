package com.inventory.management.controller.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Checks the stock and order endpoints of the REST API.
 */
class StockAndOrderApiTests extends AbstractApiTests {

    private String stockBody(String sku, int quantity, String reason) {
        return "{\"productId\":" + productId(sku) + ",\"quantity\":" + quantity
                + (reason == null ? "" : ",\"reason\":\"" + reason + "\"") + "}";
    }

    private String orderBody(String discount, String sku1, int quantity1, String sku2, int quantity2) {
        return """
                {"customerId":%d,"discountAmount":%s,"notes":"API test",
                 "items":[{"productId":%d,"quantity":%d},{"productId":%d,"quantity":%d}]}
                """.formatted(customerId("9876500011"), discount,
                productId(sku1), quantity1, productId(sku2), quantity2);
    }

    // ---------- stock ----------

    @Test
    void stockSummaryAndLowStock() throws Exception {
        mockMvc.perform(get("/api/stock/summary").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeProducts").value(15))
                .andExpect(jsonPath("$.lowStockProducts").value(2))
                .andExpect(jsonPath("$.outOfStockProducts").value(0))
                .andExpect(jsonPath("$.totalUnits").value(1228));

        mockMvc.perform(get("/api/stock/low").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].sku").value("OFF-003"))
                .andExpect(jsonPath("$[0].shortfall").value(5))
                .andExpect(jsonPath("$[1].sku").value("MOB-003"));
    }

    @Test
    void stockHistoryFilters() throws Exception {
        mockMvc.perform(get("/api/stock/history").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(34));

        mockMvc.perform(get("/api/stock/history").param("type", "ORDER_SALE").with(admin()))
                .andExpect(jsonPath("$.totalElements").value(14));

        mockMvc.perform(get("/api/stock/history").param("keyword", "mob-003").with(admin()))
                .andExpect(jsonPath("$.totalElements").value(4));

        mockMvc.perform(get("/api/stock/history").param("from", "2026-12-01").param("to", "2026-12-01")
                        .with(admin()))
                .andExpect(jsonPath("$.totalElements").value(7));

        mockMvc.perform(get("/api/stock/history").param("type", "NOT_A_TYPE").with(admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void stockInOutAndAdjustWork() throws Exception {
        mockMvc.perform(post("/api/stock/in").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(stockBody("ELC-001", 12, "API purchase")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionType").value("STOCK_IN"))
                .andExpect(jsonPath("$.quantityBefore").value(38))
                .andExpect(jsonPath("$.quantityAfter").value(50));
        assertEquals(50, quantityOf("ELC-001"));

        mockMvc.perform(post("/api/stock/out").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(stockBody("ELC-001", 5, "API damage")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionType").value("STOCK_OUT"))
                .andExpect(jsonPath("$.quantityChange").value(-5))
                .andExpect(jsonPath("$.quantityAfter").value(45));

        mockMvc.perform(post("/api/stock/adjust").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId("ELC-001")
                                + ",\"newQuantity\":30,\"reason\":\"API count\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transactionType").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.quantityChange").value(-15))
                .andExpect(jsonPath("$.quantityAfter").value(30));
        assertEquals(30, quantityOf("ELC-001"));
    }

    @Test
    void stockRulesGiveUnprocessableErrors() throws Exception {
        // More than available
        mockMvc.perform(post("/api/stock/out").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(stockBody("ELC-001", 999, "Too many")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());

        // Stock out without a reason
        mockMvc.perform(post("/api/stock/out").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(stockBody("ELC-001", 1, null)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors.reason").exists());

        // Adjusting to the same quantity
        mockMvc.perform(post("/api/stock/adjust").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId("ELC-001")
                                + ",\"newQuantity\":38,\"reason\":\"No change\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors.newQuantity").exists());

        assertEquals(38, quantityOf("ELC-001"));
    }

    @Test
    void invalidStockRequestAndUnknownProduct() throws Exception {
        mockMvc.perform(post("/api/stock/in").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.productId").exists())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());

        mockMvc.perform(post("/api/stock/in").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":999999,\"quantity\":5}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- orders: reading ----------

    @Test
    void orderListFiltersAndDetail() throws Exception {
        mockMvc.perform(get("/api/orders").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.content[0].orderNumber").value("ORD-20261201-002"));

        mockMvc.perform(get("/api/orders").param("status", "CANCELLED").with(staff()))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/orders").param("keyword", "amit").with(staff()))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/orders/" + orderId("ORD-20261118-001")).with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.customerName").value("Amit Verma"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.nextStatuses.length()").value(0))
                .andExpect(jsonPath("$.canCancel").value(false));

        mockMvc.perform(get("/api/orders/" + orderId("ORD-20261201-001")).with(staff()))
                .andExpect(jsonPath("$.nextStatuses[0]").value("CONFIRMED"))
                .andExpect(jsonPath("$.canCancel").value(true));
    }

    @Test
    void unknownOrderGivesNotFound() throws Exception {
        mockMvc.perform(get("/api/orders/999999").with(staff()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Order not found with id 999999"));
    }

    // ---------- orders: creating ----------

    @Test
    void staffCanCreateOrder() throws Exception {
        mockMvc.perform(post("/api/orders").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody("195", "ELC-001", 2, "CMP-001", 3)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.orderNumber").exists())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.subtotal").value(18195.0))
                .andExpect(jsonPath("$.discountAmount").value(195.0))
                .andExpect(jsonPath("$.totalAmount").value(18000.0))
                .andExpect(jsonPath("$.createdByName").value("Rahul Sharma"));

        assertEquals(36, quantityOf("ELC-001"));
        assertEquals(164, quantityOf("CMP-001"));
        assertEquals(7, customerOrderRepository.count());
    }

    @Test
    void invalidOrderGivesFieldErrors() throws Exception {
        mockMvc.perform(post("/api/orders").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.customerId").exists())
                .andExpect(jsonPath("$.fieldErrors.items").exists());

        mockMvc.perform(post("/api/orders").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":" + customerId("9876500011")
                                + ",\"items\":[{\"quantity\":0}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['items[0].productId']").exists())
                .andExpect(jsonPath("$.fieldErrors['items[0].quantity']").exists());

        assertEquals(6, customerOrderRepository.count());
    }

    @Test
    void insufficientStockAndDiscountRulesGiveUnprocessable() throws Exception {
        // OFF-003 has only 5 units, so nothing is saved and ELC-001 stays untouched
        mockMvc.perform(post("/api/orders").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody("0", "ELC-001", 2, "OFF-003", 6)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));

        assertEquals(38, quantityOf("ELC-001"));
        assertEquals(5, quantityOf("OFF-003"));
        assertEquals(6, customerOrderRepository.count());

        // A discount larger than the subtotal
        mockMvc.perform(post("/api/orders").with(staff())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody("999999", "ELC-002", 1, "CMP-001", 1)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors.discountAmount").exists());

        assertEquals(6, customerOrderRepository.count());
    }

    // ---------- orders: status and cancel ----------

    @Test
    void statusCanMoveStepByStep() throws Exception {
        Long id = orderId("ORD-20261201-001");

        mockMvc.perform(patch("/api/orders/" + id + "/status").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.nextStatuses[0]").value("SHIPPED"));

        // Skipping a step is refused
        mockMvc.perform(patch("/api/orders/" + id + "/status").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Cancelling has its own endpoint
        mockMvc.perform(patch("/api/orders/" + id + "/status").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(patch("/api/orders/" + id + "/status").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    void invalidStatusRequestsGiveBadRequest() throws Exception {
        Long id = orderId("ORD-20261201-001");

        mockMvc.perform(patch("/api/orders/" + id + "/status").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"FLYING\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/orders/" + id + "/status").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status").exists());
    }

    @Test
    void cancelRulesDependOnTheRole() throws Exception {
        // STAFF can cancel a PENDING order: 20 x OFF-001, 6 x OFF-002, 3 x OFF-003
        mockMvc.perform(post("/api/orders/" + orderId("ORD-20261201-001") + "/cancel").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(295, quantityOf("OFF-001"));

        // STAFF cannot cancel a CONFIRMED order
        Long confirmedId = orderId("ORD-20261130-001");
        mockMvc.perform(post("/api/orders/" + confirmedId + "/cancel").with(staff()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
        assertEquals(28, quantityOf("NET-001"));

        // ADMIN can
        mockMvc.perform(post("/api/orders/" + confirmedId + "/cancel").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(30, quantityOf("NET-001"));

        // A cancelled order cannot be cancelled again
        mockMvc.perform(post("/api/orders/" + confirmedId + "/cancel").with(admin()))
                .andExpect(status().isUnprocessableEntity());
    }
}