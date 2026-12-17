package com.inventory.management.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.CategoryRequest;
import com.inventory.management.dto.CategoryResponse;
import com.inventory.management.entity.Category;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.repository.ProductRepository;

/**
 * Business logic for categories. Reading is open to every logged-in user
 * (staff need the list for the product filter). Changing needs the ADMIN role.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        return toResponse(getCategory(id));
    }

    /** Fills the edit form with the current values. */
    @Transactional(readOnly = true)
    public CategoryRequest getRequestForEdit(Long id) {
        Category category = getCategory(id);
        CategoryRequest request = new CategoryRequest();
        request.setName(category.getName());
        request.setDescription(category.getDescription());
        return request;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Category \"" + name + "\" already exists");
        }
        Category category = new Category(name, cleanText(request.getDescription()));
        return toResponse(saveCategory(category, name));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getCategory(id);
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException("Category \"" + name + "\" already exists");
        }
        category.setName(name);
        category.setDescription(cleanText(request.getDescription()));
        return toResponse(saveCategory(category, name));
    }

    /** A category can only be deleted when no product (even a hidden one) uses it. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void delete(Long id) {
        Category category = getCategory(id);
        if (productRepository.existsByCategoryId(id)) {
            throw new BusinessRuleException("Category \"" + category.getName()
                    + "\" cannot be deleted because products still use it.");
        }
        categoryRepository.delete(category);
    }

    // ---------- private helpers ----------

    private Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id " + id));
    }

    /** The database also has a unique rule; this turns its error into our own message. */
    private Category saveCategory(Category category, String name) {
        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Category \"" + name + "\" already exists");
        }
    }

    private CategoryResponse toResponse(Category category) {
        long productCount = productRepository.countByCategoryIdAndActiveTrue(category.getId());
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription(),
                productCount, category.getCreatedAt());
    }

    /** Trims the text and returns null when nothing is left. */
    private String cleanText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}