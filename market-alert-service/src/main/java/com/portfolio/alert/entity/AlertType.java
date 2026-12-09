package com.portfolio.alert.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * Type of alert threshold rule (`UPPER` or `LOWER`).
 */
public enum AlertType {
    UPPER("Upper threshold"),
    LOWER("Lower threshold");

    private final String label;

    AlertType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @JsonCreator
    public static AlertType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if ("UPPER THRESHOLD".equals(normalized)) {
            return UPPER;
        }
        if ("LOWER THRESHOLD".equals(normalized)) {
            return LOWER;
        }
        return AlertType.valueOf(normalized);
    }
}
