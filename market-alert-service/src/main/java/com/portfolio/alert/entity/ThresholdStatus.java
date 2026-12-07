package com.portfolio.alert.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * Status of an alert threshold configuration (`ACTIVE` or `INACTIVE`).
 */
public enum ThresholdStatus {
    ACTIVE,
    INACTIVE;

    @JsonCreator
    public static ThresholdStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return ThresholdStatus.valueOf(value.trim().toUpperCase());
    }
}
