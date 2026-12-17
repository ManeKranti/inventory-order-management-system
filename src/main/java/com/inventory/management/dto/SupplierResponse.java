package com.inventory.management.dto;

import java.time.LocalDateTime;

/**
 * Supplier data sent to the pages. productCount is the number of active products.
 */
public class SupplierResponse {

    private final Long id;
    private final String name;
    private final String contactPerson;
    private final String email;
    private final String phone;
    private final String address;
    private final String city;
    private final long productCount;
    private final LocalDateTime createdAt;

    public SupplierResponse(Long id, String name, String contactPerson, String email, String phone,
                            String address, String city, long productCount, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.city = city;
        this.productCount = productCount;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public long getProductCount() {
        return productCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}