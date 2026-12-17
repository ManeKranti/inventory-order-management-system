package com.inventory.management.controller.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.inventory.management.entity.User;

/**
 * Checks HTTP Basic login, the JSON 401 and 403 answers, and the role rules of the API.
 */
class ApiAuthenticationTests extends AbstractApiTests {

    @Test
    void requestWithoutCredentialsGetsJson401() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void wrongPasswordAndUnknownUserAreRejected() throws Exception {
        mockMvc.perform(get("/api/auth/me").with(httpBasic("admin", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/auth/me").with(httpBasic("nobody", "Admin@123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledUserIsRejected() throws Exception {
        User staff2 = userRepository.findByUsername("staff2").orElseThrow();
        staff2.setEnabled(false);
        userRepository.saveAndFlush(staff2);

        mockMvc.perform(get("/api/auth/me").with(httpBasic("staff2", "Staff@123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meReturnsTheLoggedInUser() throws Exception {
        mockMvc.perform(get("/api/auth/me").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.fullName").value("System Administrator"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(get("/api/auth/me").with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("staff1"))
                .andExpect(jsonPath("$.role").value("STAFF"));
    }

    @Test
    void staffCanReadButNotChangeAdminAreas() throws Exception {
        // Allowed for STAFF
        mockMvc.perform(get("/api/products").with(staff())).andExpect(status().isOk());
        mockMvc.perform(get("/api/categories").with(staff())).andExpect(status().isOk());
        mockMvc.perform(get("/api/customers").with(staff())).andExpect(status().isOk());
        mockMvc.perform(get("/api/orders").with(staff())).andExpect(status().isOk());
        mockMvc.perform(get("/api/stock/low").with(staff())).andExpect(status().isOk());

        // Forbidden for STAFF, answered with JSON
        mockMvc.perform(post("/api/categories").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mockMvc.perform(post("/api/products").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/suppliers").with(staff())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/stock/summary").with(staff())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/stock/history").with(staff())).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/stock/in").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/customers/1").with(staff())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanOpenEveryArea() throws Exception {
        String[] addresses = { "/api/products", "/api/categories", "/api/suppliers", "/api/customers",
                "/api/orders", "/api/stock/summary", "/api/stock/low", "/api/stock/history" };
        for (String address : addresses) {
            mockMvc.perform(get(address).with(admin())).andExpect(status().isOk());
        }
    }

    @Test
    void apiNeedsNoCsrfToken() throws Exception {
        mockMvc.perform(post("/api/categories").with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Csrf Free Category\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void unknownApiAddressNeedsLogin() throws Exception {
        mockMvc.perform(get("/api/nothing-here"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void webPagesStillRedirectToTheLoginPage() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}