package com.inventory.management.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.SupplierProductResponse;
import com.inventory.management.dto.SupplierRequest;
import com.inventory.management.dto.SupplierResponse;
import com.inventory.management.entity.Product;
import com.inventory.management.entity.Supplier;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.SupplierRepository;

/**
 * Business logic for suppliers. Every method needs the ADMIN role.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;

    public SupplierService(SupplierRepository supplierRepository, ProductRepository productRepository) {
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
    }

    // ---------- reading ----------

    /** Searches by name, contact person, email, phone or city, one page at a time (sorted by name). */
    @Transactional(readOnly = true)
    public Page<SupplierResponse> search(String keyword, int page, int size) {
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by("name").ascending());
        return supplierRepository.search(cleanKeyword, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public SupplierResponse findById(Long id) {
        return toResponse(getSupplier(id));
    }

    /** Fills the edit form with the current values. */
    @Transactional(readOnly = true)
    public SupplierRequest getRequestForEdit(Long id) {
        Supplier supplier = getSupplier(id);
        SupplierRequest request = new SupplierRequest();
        request.setName(supplier.getName());
        request.setContactPerson(supplier.getContactPerson());
        request.setEmail(supplier.getEmail());
        request.setPhone(supplier.getPhone());
        request.setAddress(supplier.getAddress());
        request.setCity(supplier.getCity());
        return request;
    }

    /** The active products this supplier provides, sorted by name. */
    @Transactional(readOnly = true)
    public List<SupplierProductResponse> getProducts(Long supplierId) {
        getSupplier(supplierId);
        return productRepository.findBySupplierIdAndActiveTrueOrderByNameAsc(supplierId).stream()
                .map(product -> new SupplierProductResponse(product.getId(), product.getSku(),
                        product.getName(), product.getQuantity(), product.getMinStockLevel(),
                        product.isLowStock()))
                .toList();
    }

    // ---------- changing ----------

    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        checkDuplicateEmail(request, null);
        Supplier supplier = new Supplier();
        applyRequest(supplier, request);
        return toResponse(saveSupplier(supplier));
    }

    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request) {
        Supplier supplier = getSupplier(id);
        checkDuplicateEmail(request, id);
        applyRequest(supplier, request);
        return toResponse(saveSupplier(supplier));
    }

    /**
     * Deletes a supplier safely.
     * A supplier that still has active products cannot be deleted.
     * Hidden (deleted) products only lose their link to the supplier, so they never block it.
     */
    @Transactional
    public void delete(Long id) {
        Supplier supplier = getSupplier(id);
        if (productRepository.countBySupplierIdAndActiveTrue(id) > 0) {
            throw new BusinessRuleException("Supplier \"" + supplier.getName()
                    + "\" cannot be deleted because active products still use it. "
                    + "Change the supplier of those products first.");
        }
        for (Product hiddenProduct : productRepository.findBySupplierId(id)) {
            hiddenProduct.setSupplier(null);
        }
        supplierRepository.delete(supplier);
    }

    // ---------- private helpers ----------

    private Supplier getSupplier(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id " + id));
    }

    /** Supplier email is optional, but unique when given. */
    private void checkDuplicateEmail(SupplierRequest request, Long id) {
        String email = request.getEmail();
        if (email == null) {
            return;
        }
        boolean taken = (id == null)
                ? supplierRepository.existsByEmailIgnoreCase(email)
                : supplierRepository.existsByEmailIgnoreCaseAndIdNot(email, id);
        if (taken) {
            throw new DuplicateResourceException("email",
                    "A supplier with email " + email + " already exists");
        }
    }

    private void applyRequest(Supplier supplier, SupplierRequest request) {
        supplier.setName(request.getName().trim());
        supplier.setContactPerson(cleanText(request.getContactPerson()));
        supplier.setEmail(request.getEmail());
        supplier.setPhone(request.getPhone());
        supplier.setAddress(cleanText(request.getAddress()));
        supplier.setCity(cleanText(request.getCity()));
    }

    /** The database also has a unique rule on email; this turns its error into our own message. */
    private Supplier saveSupplier(Supplier supplier) {
        try {
            return supplierRepository.saveAndFlush(supplier);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("email", "A supplier with this email already exists");
        }
    }

    private String cleanText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private SupplierResponse toResponse(Supplier supplier) {
        long productCount = productRepository.countBySupplierIdAndActiveTrue(supplier.getId());
        return new SupplierResponse(supplier.getId(), supplier.getName(), supplier.getContactPerson(),
                supplier.getEmail(), supplier.getPhone(), supplier.getAddress(), supplier.getCity(),
                productCount, supplier.getCreatedAt());
    }
}