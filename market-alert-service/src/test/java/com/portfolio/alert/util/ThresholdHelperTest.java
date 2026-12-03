package com.portfolio.alert.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ThresholdHelperTest {

    @Test
    @DisplayName("Helper: Normalize ticker symbol and user ID")
    void testNormalization() {
        assertEquals("RELIANCE", ThresholdHelper.normalizeTickerSymbol("  reliance  "));
        assertEquals("TCS", ThresholdHelper.normalizeTickerSymbol("tcs"));
        assertNull(ThresholdHelper.normalizeTickerSymbol(null));

        assertEquals("user101@example.com", ThresholdHelper.normalizeUserId("  user101@example.com  "));
        assertNull(ThresholdHelper.normalizeUserId(null));
    }
}
