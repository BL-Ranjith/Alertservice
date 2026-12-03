package com.portfolio.alert.util;

/**
 * Common general utilities for data normalization and sanitization.
 */
public final class ThresholdHelper {

    private ThresholdHelper() {
        // Prevent instantiation
    }

    /**
     * Normalizes a ticker symbol (trimmed and uppercase, matching stocks.ticker_symbol).
     */
    public static String normalizeTickerSymbol(String tickerSymbol) {
        if (tickerSymbol == null) {
            return null;
        }
        return tickerSymbol.trim().toUpperCase();
    }

    /**
     * Normalizes a user identifier (trimmed, matching holdings.user_id).
     */
    public static String normalizeUserId(String userId) {
        if (userId == null) {
            return null;
        }
        return userId.trim();
    }
}
