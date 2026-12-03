package com.portfolio.alert.validator;

import com.portfolio.alert.exception.InvalidThresholdException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ThresholdValidatorTest {

    private final ThresholdValidator validator = new ThresholdValidator();

    @Test
    @DisplayName("Validator: Valid percentages pass without exception")
    void validatePercentages_Valid() {
        assertDoesNotThrow(() ->
                validator.validatePercentages(new BigDecimal("5.00"), new BigDecimal("-3.00")));
    }

    @Test
    @DisplayName("Validator: Null parameters throw InvalidThresholdException")
    void validatePercentages_Null() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.validatePercentages(null, new BigDecimal("-3.00")));
        assertThrows(InvalidThresholdException.class, () ->
                validator.validatePercentages(new BigDecimal("5.00"), null));
    }

    @Test
    @DisplayName("Validator: Zero or negative upper threshold throws InvalidThresholdException")
    void validatePercentages_InvalidUpper() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.validatePercentages(BigDecimal.ZERO, new BigDecimal("-3.00")));
        assertThrows(InvalidThresholdException.class, () ->
                validator.validatePercentages(new BigDecimal("-1.50"), new BigDecimal("-3.00")));
    }

    @Test
    @DisplayName("Validator: Zero or positive lower threshold throws InvalidThresholdException")
    void validatePercentages_InvalidLower() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.validatePercentages(new BigDecimal("5.00"), BigDecimal.ZERO));
        assertThrows(InvalidThresholdException.class, () ->
                validator.validatePercentages(new BigDecimal("5.00"), new BigDecimal("2.50")));
    }
}
