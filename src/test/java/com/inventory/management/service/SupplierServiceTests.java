package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.SupplierProductResponse;
import com.inventory.management.dto.SupplierRequest;
import com.inventory.management.dto.SupplierResponse;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.ProductRepository;

/**
 * Checks SupplierService against the sample data. Every test is rolled back.
 * All tests run as ADMIN unless a test says otherwise.
 */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class SupplierServiceTests {

    @Autowired
    private SupplierService supplierService;
    @Autowired
    private ProductService productService;
    @Autowired
    private ProductRepository productRepository;

    private SupplierRequest request(String name, String phone, String email) {
        SupplierRequest request = new SupplierRequest();
        request.setName(name);
        request.setContactPerson("Test Person");
        request.setPhone(phone);
        request.setEmail(email);
        request.setCity("Pune");
        request.setAddress("Test address");
        return request;
    }

    private Long idOf(String keyword) {
        return supplierService.search(keyword, 0, 10).getContent().get(0).getId();
    }

    @Test
    void searchFindsSuppliersAndCountsActiveProducts() {
        Page<SupplierResponse> all = supplierService.search(null, 0, 10);
        assertEquals(5, all.getTotalElements());
        assertEquals("Global Gadgets Pvt Ltd", all.getContent().get(0).getName());

        Page<SupplierResponse> byName = supplierService.search("tech", 0, 10);
        assertEquals(1, byName.getTotalElements());
        assertEquals("TechSource Distributors", byName.getContent().get(0).getName());
        assertEquals(4L, byName.getContent().get(0).getProductCount());

        assertEquals(1, supplierService.search("mumbai", 0, 10).getTotalElements());
        assertEquals(1, supplierService.search("9822000003", 0, 10).getTotalElements());
    }

    @Test
    void supplierProductsAreSortedByName() {
        List<SupplierProductResponse> products = supplierService.getProducts(idOf("TechSource"));

        assertEquals(4, products.size());
        assertEquals("LED Monitor 22 inch", products.get(0).getName());
        assertEquals("Wireless Mouse", products.get(3).getName());
    }

    @Test
    void adminCanCreateSupplierWithCleanedValues() {
        SupplierRequest request = request("  New Supplier  ", "(98220) 00-099", "");

        SupplierResponse created = supplierService.create(request);

        assertNotNull(created.getId());
        assertEquals("New Supplier", created.getName());
        assertEquals("9822000099", created.getPhone());
        assertNull(created.getEmail());
        assertEquals(0L, created.getProductCount());
    }

    @Test
    void duplicateEmailIsRejected() {
        DuplicateResourceException error = assertThrows(DuplicateResourceException.class,
                () -> supplierService.create(request("Copy", "9822000098", "SALES@TECHSOURCE.EXAMPLE.COM")));

        assertEquals("email", error.getField());
    }

    @Test
    void adminCanUpdateSupplierAndKeepOwnEmail() {
        Long id = idOf("TechSource");

        SupplierResponse updated = supplierService.update(id,
                request("TechSource Updated", "9822000001", "sales@techsource.example.com"));

        assertEquals("TechSource Updated", updated.getName());

        assertThrows(DuplicateResourceException.class,
                () -> supplierService.update(id, request("TechSource Updated", "9822000001", "info@globalgadgets.example.com")));
    }

    @Test
    void supplierWithActiveProductsCannotBeDeleted() {
        Long id = idOf("TechSource");

        assertThrows(BusinessRuleException.class, () -> supplierService.delete(id));
    }

    @Test
    void unusedSupplierCanBeDeleted() {
        SupplierResponse created = supplierService.create(request("Temporary Supplier", "9822000097", null));

        supplierService.delete(created.getId());

        assertThrows(ResourceNotFoundException.class, () -> supplierService.findById(created.getId()));
    }

    @Test
    void supplierWithOnlyHiddenProductsCanBeDeleted() {
        Long supplierId = idOf("NetLink");
        Long productId = productRepository.findBySku("NET-001").orElseThrow().getId();

        // The product has stock history, so deleting it only hides it
        assertFalse(productService.delete(productId));

        supplierService.delete(supplierId);

        assertThrows(ResourceNotFoundException.class, () -> supplierService.findById(supplierId));
        assertNull(productRepository.findBySku("NET-001").orElseThrow().getSupplier());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCannotUseSupplierService() {
        SupplierRequest request = request("Staff Supplier", "9822000096", null);

        assertThrows(AccessDeniedException.class, () -> supplierService.search(null, 0, 10));
        assertThrows(AccessDeniedException.class, () -> supplierService.create(request));
        assertThrows(AccessDeniedException.class, () -> supplierService.delete(1L));
    }
}