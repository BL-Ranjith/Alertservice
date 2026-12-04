package com.portfolio.alert.validator;

import com.portfolio.alert.exception.InvalidThresholdException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ThresholdValidatorTest {

    private final ThresholdValidator validator = new ThresholdValidator();

    @Test
    @DisplayName("Validator CREATE: Unsigned positive lower (e.g. 10) is automatically converted to -10.00")
    void resolveForCreate_UnsignedLowerAutoConvertedToNegative() {
        ThresholdValidator.ResolvedPercentages resolved = validator.resolveForCreate(
                new BigDecimal("10"), new BigDecimal("10"));
        assertEquals(new BigDecimal("10.00"), resolved.upper());
        assertEquals(new BigDecimal("-10.00"), resolved.lower());
    }

    @Test
    @DisplayName("Validator CREATE: Negative lower (-3.00) also normalizes cleanly to -3.00")
    void resolveForCreate_SignedLowerNormalized() {
        ThresholdValidator.ResolvedPercentages resolved = validator.resolveForCreate(
                new BigDecimal("5.00"), new BigDecimal("-3.00"));
        assertEquals(new BigDecimal("5.00"), resolved.upper());
        assertEquals(new BigDecimal("-3.00"), resolved.lower());
    }

    @Test
    @DisplayName("Validator CREATE: Only upper provided defaults lower to 0.00 (no alert)")
    void resolveForCreate_OnlyUpperDefaultsLowerToZero() {
        ThresholdValidator.ResolvedPercentages resolved = validator.resolveForCreate(
                new BigDecimal("10.00"), null);
        assertEquals(new BigDecimal("10.00"), resolved.upper());
        assertEquals(new BigDecimal("0.00"), resolved.lower());
    }

    @Test
    @DisplayName("Validator CREATE: Only lower provided (unsigned 8) becomes -8.00 and defaults upper to 0.00")
    void resolveForCreate_OnlyLowerDefaultsUpperToZero() {
        ThresholdValidator.ResolvedPercentages resolved = validator.resolveForCreate(
                null, new BigDecimal("8.00"));
        assertEquals(new BigDecimal("0.00"), resolved.upper());
        assertEquals(new BigDecimal("-8.00"), resolved.lower());
    }

    @Test
    @DisplayName("Validator CREATE: Neither upper nor lower set (both null or both 0) throws InvalidThresholdException")
    void resolveForCreate_NeitherSetThrows() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(null, null));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(BigDecimal.ZERO, null));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(null, BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Validator UPDATE: Only one side provided keeps existing other side and auto-signs lower")
    void resolveForUpdate_PartialUpdateKeepsExisting() {
        ThresholdValidator.ResolvedPercentages upperUpdated = validator.resolveForUpdate(
                new BigDecimal("15.00"), null, new BigDecimal("10.00"), new BigDecimal("-5.00"));
        assertEquals(new BigDecimal("15.00"), upperUpdated.upper());
        assertEquals(new BigDecimal("-5.00"), upperUpdated.lower());

        ThresholdValidator.ResolvedPercentages lowerUpdated = validator.resolveForUpdate(
                null, new BigDecimal("4.00"), new BigDecimal("15.00"), new BigDecimal("-5.00"));
        assertEquals(new BigDecimal("15.00"), lowerUpdated.upper());
        assertEquals(new BigDecimal("-4.00"), lowerUpdated.lower());
    }

    @Test
    @DisplayName("Validator UPDATE: Setting upper or lower to 0 / 0.00 throws InvalidThresholdException")
    void resolveForUpdate_ZeroThrowsValidation() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForUpdate(BigDecimal.ZERO, null, new BigDecimal("10.00"), new BigDecimal("-5.00")));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForUpdate(null, new BigDecimal("0.00"), new BigDecimal("10.00"), new BigDecimal("-5.00")));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForUpdate(BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("10.00"), new BigDecimal("-5.00")));
    }

    @Test
    @DisplayName("Validator UPDATE: Omitting one side keeps existing 0.00 when previously unset")
    void resolveForUpdate_OmittedSidePreservesExistingZero() {
        ThresholdValidator.ResolvedPercentages resolved = validator.resolveForUpdate(
                new BigDecimal("15.00"), null, new BigDecimal("10.00"), new BigDecimal("0.00"));
        assertEquals(new BigDecimal("15.00"), resolved.upper());
        assertEquals(new BigDecimal("0.00"), resolved.lower());
    }

    @Test
    @DisplayName("Validator UPDATE: Null existing fallback to 0.00 when omitted on update")
    void resolveForUpdate_NullExistingFallbacksToZero() {
        ThresholdValidator.ResolvedPercentages upperOnly = validator.resolveForUpdate(
                new BigDecimal("12.00"), null, null, null);
        assertEquals(new BigDecimal("12.00"), upperOnly.upper());
        assertEquals(new BigDecimal("0.00"), upperOnly.lower());

        ThresholdValidator.ResolvedPercentages lowerOnly = validator.resolveForUpdate(
                null, new BigDecimal("6.00"), null, null);
        assertEquals(new BigDecimal("0.00"), lowerOnly.upper());
        assertEquals(new BigDecimal("-6.00"), lowerOnly.lower());
    }

    @Test
    @DisplayName("Validator UPDATE: Both null throws InvalidThresholdException")
    void resolveForUpdate_BothNullThrows() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForUpdate(null, null, new BigDecimal("10.00"), new BigDecimal("-5.00")));
    }

    @Test
    @DisplayName("Validator: Out of range or negative upper throws InvalidThresholdException")
    void resolve_InvalidBoundsThrows() {
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(new BigDecimal("-1.50"), null));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(new BigDecimal("500.01"), null));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForCreate(null, new BigDecimal("100.01")));
        assertThrows(InvalidThresholdException.class, () ->
                validator.resolveForUpdate(new BigDecimal("-1.50"), null, BigDecimal.ZERO, BigDecimal.ZERO));
    }
}
