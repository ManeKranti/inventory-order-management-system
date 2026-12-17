package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.CategoryRequest;
import com.inventory.management.dto.CategoryResponse;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CategoryRepository;

/**
 * Checks CategoryService against the sample data. Every test is rolled back.
 */
@SpringBootTest
@Transactional
class CategoryServiceTests {

    @Autowired
    private CategoryService categoryService;
    @Autowired
    private CategoryRepository categoryRepository;

    private CategoryRequest request(String name, String description) {
        CategoryRequest request = new CategoryRequest();
        request.setName(name);
        request.setDescription(description);
        return request;
    }

    private Long idOf(String name) {
        return categoryRepository.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    @Test
    void findAllReturnsSortedCategoriesWithActiveProductCounts() {
        List<CategoryResponse> categories = categoryService.findAll();
        assertEquals(6, categories.size());
        assertEquals("Computer Accessories", categories.get(0).getName());

        Map<String, Long> counts = categories.stream()
                .collect(Collectors.toMap(CategoryResponse::getName, CategoryResponse::getProductCount));
        assertEquals(3L, (long) counts.get("Electronics"));
        assertEquals(3L, (long) counts.get("Computer Accessories"));
        assertEquals(3L, (long) counts.get("Mobile Accessories"));
        assertEquals(3L, (long) counts.get("Office Stationery"));
        assertEquals(2L, (long) counts.get("Furniture"));
        assertEquals(1L, (long) counts.get("Networking"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanCreateCategoryAndNameIsTrimmed() {
        CategoryResponse created = categoryService.create(request("  Test Category  ", "   "));

        assertNotNull(created.getId());
        assertEquals("Test Category", created.getName());
        assertNull(created.getDescription());
        assertEquals(0L, created.getProductCount());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void duplicateNameIsRejectedIgnoringCase() {
        assertThrows(DuplicateResourceException.class,
                () -> categoryService.create(request("electronics", null)));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void updateKeepsOwnNameButRejectsNameOfAnotherCategory() {
        Long electronicsId = idOf("Electronics");

        CategoryResponse updated = categoryService.update(electronicsId, request("Electronics", "New text"));
        assertEquals("New text", updated.getDescription());

        assertThrows(DuplicateResourceException.class,
                () -> categoryService.update(electronicsId, request("Furniture", null)));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void categoryWithProductsCannotBeDeleted() {
        Long electronicsId = idOf("Electronics");
        assertThrows(BusinessRuleException.class, () -> categoryService.delete(electronicsId));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void emptyCategoryCanBeDeleted() {
        CategoryResponse created = categoryService.create(request("Temporary", null));

        categoryService.delete(created.getId());

        assertThrows(ResourceNotFoundException.class, () -> categoryService.findById(created.getId()));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCanReadButCannotChangeCategories() {
        assertEquals(6, categoryService.findAll().size());

        CategoryRequest request = request("Staff Category", null);
        assertThrows(AccessDeniedException.class, () -> categoryService.create(request));
        assertThrows(AccessDeniedException.class, () -> categoryService.update(1L, request));
        assertThrows(AccessDeniedException.class, () -> categoryService.delete(1L));
    }
}