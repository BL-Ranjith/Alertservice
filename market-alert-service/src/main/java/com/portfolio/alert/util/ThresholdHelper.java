package com.portfolio.alert.util;

/**
 * Common general utilities for data normalization and sanitization.
 */
public final class ThresholdHelper {

    private ThresholdHelper() {
        // Prevent instantiation
    }

    /**
     * Normalizes a stock symbol (trimmed and uppercase).
     */
    public static String normalizeStockSymbol(String stockSymbol) {
        if (stockSymbol == null) {
            return null;
        }
        return stockSymbol.trim().toUpperCase();
    }

    /**
     * Normalizes a user identifier (trimmed).
     */
    public static String normalizeUserId(String userId) {
        if (userId == null) {
            return null;
        }
        return userId.trim();
    }
}
