package com.inventory.management.controller.api;

import java.net.URI;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Small helpers shared by the REST controllers.
 */
final class ApiSupport {

    private ApiSupport() {
    }

    /** The page number cannot be negative. */
    static int page(int page) {
        return Math.max(page, 0);
    }

    /** The page size is kept between 1 and 100. */
    static int size(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    /** The address of a new item, for the Location header: the current address plus "/{id}". */
    static URI location(Object id) {
        return ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
    }
}