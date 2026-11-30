package com.portfolio.alert.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ThresholdHelperTest {

    @Test
    @DisplayName("Helper: Normalize stock symbol and user ID")
    void testNormalization() {
        assertEquals("RELIANCE", ThresholdHelper.normalizeStockSymbol("  reliance  "));
        assertEquals("TCS", ThresholdHelper.normalizeStockSymbol("tcs"));
        assertNull(ThresholdHelper.normalizeStockSymbol(null));

        assertEquals("user101", ThresholdHelper.normalizeUserId("  user101  "));
        assertNull(ThresholdHelper.normalizeUserId(null));
    }
}
