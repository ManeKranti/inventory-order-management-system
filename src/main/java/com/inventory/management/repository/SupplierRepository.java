package com.inventory.management.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventory.management.entity.Supplier;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    List<Supplier> findAllByOrderByNameAsc();

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /**
     * Search suppliers by name, contact person, email, phone or city, one page at a time.
     * Pass null as the keyword to get every supplier.
     */
    @Query("""
            SELECT s FROM Supplier s
            WHERE :keyword IS NULL
               OR LOWER(s.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(s.contactPerson) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(s.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR s.phone LIKE CONCAT('%', :keyword, '%')
               OR LOWER(s.city) LIKE LOWER(CONCAT('%', :keyword, '%'))
            """)
    Page<Supplier> search(@Param("keyword") String keyword, Pageable pageable);
}