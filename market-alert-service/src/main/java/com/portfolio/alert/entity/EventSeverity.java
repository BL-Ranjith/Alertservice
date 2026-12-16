package com.portfolio.alert.entity;

/**
 * Severity levels for US12 intelligent market events, ordered from lowest to highest urgency.
 */
public enum EventSeverity {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    CRITICAL(4);

    private final int rank;

    EventSeverity(int rank) {
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }

    public boolean isAtLeast(EventSeverity minimum) {
        if (minimum == null) {
            return true;
        }
        return this.rank >= minimum.rank;
    }
}
