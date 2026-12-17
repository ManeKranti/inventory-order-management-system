package com.inventory.management.controller.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/**
 * Checks the report endpoints of the REST API.
 */
class ReportApiTests extends AbstractApiTests {

    @Test
    void reportsNeedTheAdminRole() throws Exception {
        String[] addresses = { "/api/reports/sales/daily", "/api/reports/sales/monthly",
                "/api/reports/sales/products", "/api/reports/stock", "/api/reports/stock/low",
                "/api/reports/orders", "/api/reports/inventory" };
        for (String address : addresses) {
            mockMvc.perform(get(address).with(staff()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            mockMvc.perform(get(address))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get(address).with(admin()))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void dailySalesReport() throws Exception {
        mockMvc.perform(get("/api/reports/sales/daily")
                        .param("from", "2026-11-01").param("to", "2026-12-31").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodType").value("DAILY"))
                .andExpect(jsonPath("$.rows.length()").value(61))
                .andExpect(jsonPath("$.totalOrders").value(5))
                .andExpect(jsonPath("$.totalSubtotal").value(71196.0))
                .andExpect(jsonPath("$.totalDiscount").value(1800.0))
                .andExpect(jsonPath("$.totalSales").value(69396.0));
    }

    @Test
    void monthlySalesReport() throws Exception {
        mockMvc.perform(get("/api/reports/sales/monthly").param("year", "2026").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(12))
                .andExpect(jsonPath("$.rows[10].label").value("November 2026"))
                .andExpect(jsonPath("$.rows[10].orderCount").value(4))
                .andExpect(jsonPath("$.rows[10].total").value(61525.0))
                .andExpect(jsonPath("$.rows[11].total").value(7871.0));
    }

    @Test
    void productSalesReport() throws Exception {
        mockMvc.perform(get("/api/reports/sales/products")
                        .param("from", "2026-11-01").param("to", "2026-12-31").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(12))
                .andExpect(jsonPath("$.rows[0].sku").value("FUR-001"))
                .andExpect(jsonPath("$.rows[0].quantitySold").value(4))
                .andExpect(jsonPath("$.rows[0].revenue").value(23996.0))
                .andExpect(jsonPath("$.totalQuantity").value(54))
                .andExpect(jsonPath("$.totalRevenue").value(71196.0));
    }

    @Test
    void stockReports() throws Exception {
        mockMvc.perform(get("/api/reports/stock").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(15))
                .andExpect(jsonPath("$.totalUnits").value(1228))
                .andExpect(jsonPath("$.totalCostValue").value(850280.0))
                .andExpect(jsonPath("$.totalRetailValue").value(1206472.0))
                .andExpect(jsonPath("$.categoryNames.length()").value(6));

        mockMvc.perform(get("/api/reports/stock").param("categoryId", String.valueOf(categoryId("Electronics")))
                        .with(admin()))
                .andExpect(jsonPath("$.rows.length()").value(3));

        mockMvc.perform(get("/api/reports/stock/low").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(2))
                .andExpect(jsonPath("$.rows[0].sku").value("OFF-003"))
                .andExpect(jsonPath("$.rows[0].shortfall").value(5))
                .andExpect(jsonPath("$.totalReorderCost").value(660.0));
    }

    @Test
    void orderReport() throws Exception {
        mockMvc.perform(get("/api/reports/orders").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(6))
                .andExpect(jsonPath("$.countedOrders").value(5))
                .andExpect(jsonPath("$.cancelledOrders").value(1))
                .andExpect(jsonPath("$.netSales").value(69396.0))
                .andExpect(jsonPath("$.statusRows.length()").value(5))
                .andExpect(jsonPath("$.orders.totalElements").value(6));

        mockMvc.perform(get("/api/reports/orders").param("status", "DELIVERED").with(admin()))
                .andExpect(jsonPath("$.totalOrders").value(2))
                .andExpect(jsonPath("$.netSales").value(22888.0));
    }

    @Test
    void inventoryReport() throws Exception {
        mockMvc.perform(get("/api/reports/inventory").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecords").value(34))
                .andExpect(jsonPath("$.typeRows.length()").value(5))
                .andExpect(jsonPath("$.transactions.totalElements").value(34));

        mockMvc.perform(get("/api/reports/inventory").param("keyword", "mob-003").with(admin()))
                .andExpect(jsonPath("$.totalRecords").value(4));

        mockMvc.perform(get("/api/reports/inventory").param("type", "ORDER_SALE").with(admin()))
                .andExpect(jsonPath("$.totalRecords").value(14));
    }

    @Test
    void wrongInputGivesErrorAnswers() throws Exception {
        mockMvc.perform(get("/api/reports/sales/daily")
                        .param("from", "2026-12-31").param("to", "2026-11-01").with(admin()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.fieldErrors.from").exists());

        mockMvc.perform(get("/api/reports/sales/monthly").param("year", "1999").with(admin()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors.year").exists());

        mockMvc.perform(get("/api/reports/inventory").param("type", "NOT_A_TYPE").with(admin()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/reports/orders").param("from", "not-a-date").with(admin()))
                .andExpect(status().isBadRequest());
    }
}