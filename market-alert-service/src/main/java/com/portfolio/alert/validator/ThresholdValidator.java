package com.portfolio.alert.validator;

import com.portfolio.alert.exception.InvalidThresholdException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Dedicated validator component for alert threshold business rules.
 */
@Component
public class ThresholdValidator {

    private static final Logger logger = LoggerFactory.getLogger(ThresholdValidator.class);

    /**
     * Validates that upper threshold is positive and lower threshold is negative.
     */
    public void validatePercentages(BigDecimal upper, BigDecimal lower) {
        if (upper == null || lower == null) {
            logger.warn("Validation failed: null threshold values provided (upper={}, lower={})", upper, lower);
            throw new InvalidThresholdException("Both upper and lower threshold percentages must be specified.");
        }
        if (upper.compareTo(BigDecimal.ZERO) <= 0) {
            logger.warn("Validation failed: non-positive upper threshold provided ({})", upper);
            throw new InvalidThresholdException("Upper threshold must be positive (> 0%). Provided: " + upper + "%");
        }
        if (lower.compareTo(BigDecimal.ZERO) >= 0) {
            logger.warn("Validation failed: non-negative lower threshold provided ({})", lower);
            throw new InvalidThresholdException("Lower threshold must be negative (< 0%). Provided: " + lower + "%");
        }
    }
}
