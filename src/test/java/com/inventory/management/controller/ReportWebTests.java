package com.inventory.management.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.inventory.management.dto.InventoryReportResponse;
import com.inventory.management.dto.OrderReportResponse;
import com.inventory.management.dto.SalesReportResponse;
import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.security.CustomUserDetailsService;

/**
 * Checks the report pages and CSV downloads: who may open them, filters and the content.
 */
@SpringBootTest
@Transactional
class ReportWebTests {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CustomUserDetailsService customUserDetailsService;
    @Autowired
    private CategoryRepository categoryRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private RequestPostProcessor adminUser() {
        return user(customUserDetailsService.loadUserByUsername("admin"));
    }

    private RequestPostProcessor staffUser() {
        return user(customUserDetailsService.loadUserByUsername("staff1"));
    }

    // ---------- access ----------

    @Test
    void anonymousVisitorIsSentToLogin() throws Exception {
        mockMvc.perform(get("/reports"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void staffCannotOpenReportsOrDownloadThem() throws Exception {
        String[] addresses = { "/reports", "/reports/sales/daily", "/reports/sales/daily/csv",
                "/reports/sales/monthly", "/reports/sales/products", "/reports/stock", "/reports/stock/csv",
                "/reports/stock/low", "/reports/orders", "/reports/inventory" };
        for (String address : addresses) {
            mockMvc.perform(get(address).with(staffUser())).andExpect(status().isForbidden());
        }
    }

    @Test
    void adminCanOpenEveryReportPage() throws Exception {
        String[][] pages = {
                { "/reports", "reports/index" },
                { "/reports/sales/daily", "reports/daily-sales" },
                { "/reports/sales/monthly", "reports/monthly-sales" },
                { "/reports/sales/products", "reports/product-sales" },
                { "/reports/stock", "reports/stock" },
                { "/reports/stock/low", "reports/low-stock" },
                { "/reports/orders", "reports/orders" },
                { "/reports/inventory", "reports/inventory" } };
        for (String[] page : pages) {
            mockMvc.perform(get(page[0]).with(adminUser()))
                    .andExpect(status().isOk())
                    .andExpect(view().name(page[1]));
        }
    }

    // ---------- page content ----------

    @Test
    void dailySalesPageShowsNumbersAndChart() throws Exception {
        MvcResult result = mockMvc.perform(get("/reports/sales/daily")
                        .param("from", "2026-11-01").param("to", "2026-12-31").with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("report"))
                .andReturn();

        SalesReportResponse report = (SalesReportResponse) result.getModelAndView().getModel().get("report");
        assertEquals(61, report.getRows().size());

        String html = result.getResponse().getContentAsString();
        assertTrue(html.contains("69,396.00"));
        assertTrue(html.contains("71,196.00"));
        assertTrue(html.contains("18 Nov 2026"));
        assertTrue(html.contains("report-chart"));
        assertTrue(html.contains("/reports/sales/daily/csv"));
    }

    @Test
    void wrongDateRangeShowsAMessageAndTheDefaultReport() throws Exception {
        MvcResult result = mockMvc.perform(get("/reports/sales/daily")
                        .param("from", "2026-12-31").param("to", "2026-11-01").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();

        SalesReportResponse report = (SalesReportResponse) result.getModelAndView().getModel().get("report");
        assertEquals(30, report.getRows().size());
        assertTrue(result.getResponse().getContentAsString().contains("The start date must not be after the end date"));
    }

    @Test
    void monthlyProductAndStockPagesShowData() throws Exception {
        String monthly = mockMvc.perform(get("/reports/sales/monthly").param("year", "2026").with(adminUser()))
                .andReturn().getResponse().getContentAsString();
        assertTrue(monthly.contains("November 2026"));
        assertTrue(monthly.contains("61,525.00"));

        String products = mockMvc.perform(get("/reports/sales/products")
                        .param("from", "2026-11-01").param("to", "2026-12-31").with(adminUser()))
                .andReturn().getResponse().getContentAsString();
        assertTrue(products.contains("FUR-001"));
        assertTrue(products.contains("23,996.00"));

        String stock = mockMvc.perform(get("/reports/stock").with(adminUser()))
                .andReturn().getResponse().getContentAsString();
        assertTrue(stock.contains("850,280.00"));
        assertTrue(stock.contains("1,206,472.00"));

        String low = mockMvc.perform(get("/reports/stock/low").with(adminUser()))
                .andReturn().getResponse().getContentAsString();
        assertTrue(low.contains("OFF-003"));
        assertTrue(low.contains("660.00"));
    }

    @Test
    void stockReportCanBeFilteredByCategory() throws Exception {
        Long electronics = categoryRepository.findByNameIgnoreCase("Electronics").orElseThrow().getId();

        String html = mockMvc.perform(get("/reports/stock")
                        .param("categoryId", String.valueOf(electronics)).with(adminUser()))
                .andReturn().getResponse().getContentAsString();

        assertTrue(html.contains("ELC-001"));
        assertFalse(html.contains("CMP-001"));
        assertTrue(html.contains("369,900.00"));
    }

    @Test
    void orderAndInventoryReportsApplyTheirFilters() throws Exception {
        MvcResult orders = mockMvc.perform(get("/reports/orders").param("status", "DELIVERED").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        OrderReportResponse orderReport = (OrderReportResponse) orders.getModelAndView().getModel().get("report");
        assertEquals(2, orderReport.getTotalOrders());

        MvcResult inventory = mockMvc.perform(get("/reports/inventory")
                        .param("keyword", "mob-003").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        InventoryReportResponse inventoryReport =
                (InventoryReportResponse) inventory.getModelAndView().getModel().get("report");
        assertEquals(4, inventoryReport.getTotalRecords());

        // Empty filter boxes mean "no filter"
        MvcResult blank = mockMvc.perform(get("/reports/orders")
                        .param("from", "").param("to", "").param("status", "").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(6, ((OrderReportResponse) blank.getModelAndView().getModel().get("report")).getTotalOrders());
    }

    // ---------- CSV downloads ----------

    @Test
    void csvDownloadsHaveTheRightHeadersAndData() throws Exception {
        MvcResult result = mockMvc.perform(get("/reports/sales/daily/csv")
                        .param("from", "2026-11-01").param("to", "2026-12-31").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn();

        String contentType = result.getResponse().getContentType();
        assertNotNull(contentType);
        assertTrue(contentType.startsWith("text/csv"));
        assertTrue(result.getResponse().getHeader("Content-Disposition").contains("attachment"));
        assertTrue(result.getResponse().getHeader("Content-Disposition").contains(".csv"));

        String csv = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(csv.contains("Date,Orders,Subtotal,Discount,Total Sales"));
        assertTrue(csv.contains("18 Nov 2026,1,18195.00,0.00,18195.00"));

        String stockCsv = mockMvc.perform(get("/reports/stock/csv").with(adminUser()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(stockCsv.contains("ELC-001"));
    }

    @Test
    void csvWithAWrongDateRangeGivesBadRequest() throws Exception {
        mockMvc.perform(get("/reports/sales/daily/csv")
                        .param("from", "2026-12-31").param("to", "2026-11-01").with(adminUser()))
                .andExpect(status().isBadRequest());
    }

    // ---------- navigation ----------

    @Test
    void reportsLinkIsOnlyInTheAdminSidebar() throws Exception {
        String adminHtml = mockMvc.perform(get("/admin/dashboard").with(adminUser()))
                .andReturn().getResponse().getContentAsString();
        assertTrue(adminHtml.contains("href=\"/reports\""));

        String staffHtml = mockMvc.perform(get("/staff/dashboard").with(staffUser()))
                .andReturn().getResponse().getContentAsString();
        assertFalse(staffHtml.contains("href=\"/reports\""));
    }
}