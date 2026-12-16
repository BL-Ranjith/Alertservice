package com.portfolio.alert.entity;

/**
 * Specific US12 market event types detected from rolling baselines.
 */
public enum MarketEventType {
    PRICE_SURGE("Unusual price surge"),
    PRICE_DROP("Unusual price drop"),
    VOLUME_SPIKE("Volume spike"),
    VOLATILITY_SPIKE("Elevated volatility");

    private final String displayTitle;

    MarketEventType(String displayTitle) {
        this.displayTitle = displayTitle;
    }

    public String getDisplayTitle() {
        return displayTitle;
    }
}
