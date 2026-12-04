package com.portfolio.alert.validator;

import com.portfolio.alert.exception.InvalidThresholdException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Dedicated validator and resolver component for alert threshold business rules.
 * - Callers can pass unsigned positive numbers (e.g., 10):
 *   upper is stored as positive (+10.00) and lower is automatically converted to negative (-10.00).
 * - Unset single side defaults to 0.00 (no alert sent for that side).
 * - On create (POST), at least one non-zero threshold (upper or lower) must be set.
 */
@Component
public class ThresholdValidator {

    private static final Logger logger = LoggerFactory.getLogger(ThresholdValidator.class);
    public static final BigDecimal ZERO_THRESHOLD = new BigDecimal("0.00");
    private static final BigDecimal MAX_UPPER = new BigDecimal("500.00");
    private static final BigDecimal MAX_LOWER_MAGNITUDE = new BigDecimal("100.00");

    public record ResolvedPercentages(BigDecimal upper, BigDecimal lower) {}

    /**
     * Resolves and validates thresholds for CREATE:
     * - Rejects when neither upper nor lower is set (both null or both 0.00).
     * - Omitted single side defaults to 0.00 (disabled / no alert).
     * - Upper must be >= 0.00 (stored positive); Lower magnitude is converted to negative (<= 0.00).
     */
    public ResolvedPercentages resolveForCreate(BigDecimal requestedUpper, BigDecimal requestedLower) {
        if (requestedUpper == null && requestedLower == null) {
            logger.warn("Validation failed: neither upper nor lower threshold provided on create");
            throw new InvalidThresholdException(
                    "At least one of upperThresholdPercent or lowerThresholdPercent must be set.");
        }

        validateAndCheckBounds(requestedUpper, requestedLower);

        BigDecimal resolvedUpper = resolveUpper(requestedUpper, ZERO_THRESHOLD);
        BigDecimal resolvedLower = resolveLower(requestedLower, ZERO_THRESHOLD);

        if (resolvedUpper.compareTo(BigDecimal.ZERO) == 0 && resolvedLower.compareTo(BigDecimal.ZERO) == 0) {
            logger.warn("Validation failed: both upper and lower thresholds resolved to 0.00 on create");
            throw new InvalidThresholdException(
                    "At least one non-zero threshold (upper or lower) must be set.");
        }

        return new ResolvedPercentages(resolvedUpper, resolvedLower);
    }

    /**
     * Resolves and validates thresholds for UPDATE:
     * - At least one of upper or lower must be provided.
     * - Zero (0 / 0.00) is NOT allowed on update for either upper or lower.
     * - Upper must be > 0.00 (<= 500.00); Lower is converted to < 0.00 (magnitude <= 100.00).
     * - Omitted side preserves existing value from DB.
     */
    public ResolvedPercentages resolveForUpdate(
            BigDecimal requestedUpper,
            BigDecimal requestedLower,
            BigDecimal existingUpper,
            BigDecimal existingLower) {

        if (requestedUpper == null && requestedLower == null) {
            logger.warn("Validation failed: both upper and lower threshold values are null on update");
            throw new InvalidThresholdException(
                    "At least one of upperThresholdPercent or lowerThresholdPercent must be provided.");
        }

        if (requestedUpper != null && requestedUpper.compareTo(BigDecimal.ZERO) == 0) {
            logger.warn("Validation failed: upper threshold cannot be 0 on update");
            throw new InvalidThresholdException(
                    "Upper threshold cannot be 0 on update. Provide a value between 0.01% and 500.00%.");
        }

        if (requestedLower != null && requestedLower.compareTo(BigDecimal.ZERO) == 0) {
            logger.warn("Validation failed: lower threshold cannot be 0 on update");
            throw new InvalidThresholdException(
                    "Lower threshold cannot be 0 on update. Provide a non-zero value (magnitude 0.01% to 100.00%).");
        }

        validateAndCheckBounds(requestedUpper, requestedLower);

        BigDecimal fallbackUpper = existingUpper != null ? existingUpper : ZERO_THRESHOLD;
        BigDecimal fallbackLower = existingLower != null ? existingLower : ZERO_THRESHOLD;

        BigDecimal resolvedUpper = resolveUpper(requestedUpper, fallbackUpper);
        BigDecimal resolvedLower = resolveLower(requestedLower, fallbackLower);

        return new ResolvedPercentages(resolvedUpper, resolvedLower);
    }

    private BigDecimal resolveUpper(BigDecimal requested, BigDecimal fallback) {
        if (requested == null) {
            return fallback;
        }
        if (requested.compareTo(BigDecimal.ZERO) == 0) {
            return ZERO_THRESHOLD;
        }
        return requested.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal resolveLower(BigDecimal requested, BigDecimal fallback) {
        if (requested == null) {
            return fallback;
        }
        if (requested.compareTo(BigDecimal.ZERO) == 0) {
            return ZERO_THRESHOLD;
        }
        return requested.abs().negate().setScale(2, RoundingMode.HALF_UP);
    }

    private void validateAndCheckBounds(BigDecimal upper, BigDecimal lower) {
        if (upper != null) {
            if (upper.compareTo(BigDecimal.ZERO) < 0) {
                logger.warn("Validation failed: negative upper threshold provided ({})", upper);
                throw new InvalidThresholdException(
                        "Upper threshold must be >= 0% (0 means disabled). Provided: " + upper + "%");
            }
            if (upper.compareTo(MAX_UPPER) > 0) {
                logger.warn("Validation failed: upper threshold exceeded 500% ({})", upper);
                throw new InvalidThresholdException(
                        "Upper threshold cannot exceed 500%. Provided: " + upper + "%");
            }
        }

        if (lower != null && lower.abs().compareTo(MAX_LOWER_MAGNITUDE) > 0) {
            logger.warn("Validation failed: lower threshold magnitude exceeded 100% ({})", lower);
            throw new InvalidThresholdException(
                    "Lower threshold magnitude cannot exceed 100%. Provided: " + lower + "%");
        }
    }
}
