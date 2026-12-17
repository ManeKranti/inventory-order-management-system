package com.inventory.management.dto;

/**
 * A simple id and label pair used to fill drop-down lists (for example suppliers).
 */
public class OptionResponse {

    private final Long id;
    private final String label;

    public OptionResponse(Long id, String label) {
        this.id = id;
        this.label = label;
    }

    public Long getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }
}