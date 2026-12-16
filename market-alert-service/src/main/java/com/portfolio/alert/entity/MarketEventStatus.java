package com.portfolio.alert.entity;

/**
 * Review lifecycle state for a detected US12 market event.
 */
public enum MarketEventStatus {
    UNREAD,
    READ,
    ACKNOWLEDGED,
    CLEARED
}
