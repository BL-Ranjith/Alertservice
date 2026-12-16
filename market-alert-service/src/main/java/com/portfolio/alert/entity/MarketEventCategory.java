package com.portfolio.alert.entity;

/**
 * High-level categories for US12 intelligent market events.
 */
public enum MarketEventCategory {
    PRICE_MOVEMENT("Price movement"),
    VOLUME_SPIKE("Volume spike"),
    VOLATILITY("Volatility");

    private final String label;

    MarketEventCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
