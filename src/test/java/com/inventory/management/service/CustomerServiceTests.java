package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.CustomerOrderHistoryResponse;
import com.inventory.management.dto.CustomerRequest;
import com.inventory.management.dto.CustomerResponse;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CustomerRepository;

/**
 * Checks CustomerService against the sample data. Every test is rolled back.
 */
@SpringBootTest
@Transactional
class CustomerServiceTests {

    @Autowired
    private CustomerService customerService;
    @Autowired
    private CustomerRepository customerRepository;

    private CustomerRequest request(String name, String phone, String email) {
        CustomerRequest request = new CustomerRequest();
        request.setName(name);
        request.setPhone(phone);
        request.setEmail(email);
        request.setCity("Pune");
        request.setAddress("Test address");
        return request;
    }

    private Long idOfPhone(String phone) {
        return customerRepository.findByPhone(phone).orElseThrow().getId();
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void searchFindsCustomersByNamePhoneAndCity() {
        assertEquals(8, customerService.search(null, 0, 10).getTotalElements());
        assertEquals(8, customerService.search("   ", 0, 10).getTotalElements());
        assertEquals(3, customerService.search("pune", 0, 10).getTotalElements());
        assertEquals(1, customerService.search("AMIT", 0, 10).getTotalElements());

        Page<CustomerResponse> byPhone = customerService.search("9876500013", 0, 10);
        assertEquals(1, byPhone.getTotalElements());
        assertEquals("Rohan Mehta", byPhone.getContent().get(0).getName());

        Page<CustomerResponse> firstPage = customerService.search(null, 0, 3);
        assertEquals(3, firstPage.getContent().size());
        assertEquals("Amit Verma", firstPage.getContent().get(0).getName());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void historyShowsOrdersAndTotalSpentWithoutCancelledOrders() {
        CustomerOrderHistoryResponse amit = customerService.getOrderHistory(idOfPhone("9876500011"));
        assertEquals(1, amit.getTotalOrders());
        assertEquals("ORD-20261118-001", amit.getOrders().get(0).getOrderNumber());
        assertEquals(OrderStatus.DELIVERED, amit.getOrders().get(0).getStatus());
        assertEquals("Rahul Sharma", amit.getOrders().get(0).getCreatedByName());
        assertEquals(0, new BigDecimal("18195").compareTo(amit.getTotalSpent()));

        // Neha has one order, but it was cancelled, so nothing counts as spent
        CustomerOrderHistoryResponse neha = customerService.getOrderHistory(idOfPhone("9876500016"));
        assertEquals(1, neha.getTotalOrders());
        assertEquals(OrderStatus.CANCELLED, neha.getOrders().get(0).getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(neha.getTotalSpent()));

        CustomerOrderHistoryResponse karan = customerService.getOrderHistory(idOfPhone("9876500017"));
        assertEquals(0, karan.getTotalOrders());
        assertTrue(karan.getOrders().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(karan.getTotalSpent()));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCanRegisterCustomerWithCleanedPhoneAndEmptyEmail() {
        CustomerResponse created = customerService.create(request("New Customer", "98765 43-299", "   "));

        assertNotNull(created.getId());
        assertEquals("9876543299", created.getPhone());
        assertNull(created.getEmail());
        assertEquals(1, customerService.search("9876543299", 0, 10).getTotalElements());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void duplicatePhoneAndEmailAreRejected() {
        DuplicateResourceException phoneError = assertThrows(DuplicateResourceException.class,
                () -> customerService.create(request("Copy One", "9876500011", null)));
        assertEquals("phone", phoneError.getField());

        DuplicateResourceException emailError = assertThrows(DuplicateResourceException.class,
                () -> customerService.create(request("Copy Two", "9876543210", "AMIT.VERMA@EXAMPLE.COM")));
        assertEquals("email", emailError.getField());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanUpdateCustomerAndKeepOwnPhone() {
        Long id = idOfPhone("9876500011");

        CustomerResponse updated = customerService.update(id,
                request("Amit Verma Updated", "9876500011", "amit.verma@example.com"));

        assertEquals("Amit Verma Updated", updated.getName());
        assertEquals("9876500011", updated.getPhone());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void updateRejectsPhoneOfAnotherCustomer() {
        Long id = idOfPhone("9876500011");

        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> customerService.update(id, request("Amit Verma", "9876500012", null)));
        assertEquals("phone", error.getField());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCannotUpdateCustomer() {
        Long id = idOfPhone("9876500011");

        assertThrows(AccessDeniedException.class,
                () -> customerService.update(id, request("Amit Verma", "9876500011", null)));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void unknownCustomerIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> customerService.findById(999999L));
        assertThrows(ResourceNotFoundException.class, () -> customerService.getOrderHistory(999999L));
    }
}