package com.portfolio.alert.dto;

/**
 * KPI counts displayed at the top of the Market Events dashboard.
 */
public class MarketEventSummaryDto {

    private long totalEvents;
    private long unreadCount;
    private long highSeverityCount;
    private long priceMovementCount;
    private long volumeSignalCount;
    private long volatilityCount;

    public MarketEventSummaryDto() {
    }

    public MarketEventSummaryDto(long totalEvents, long unreadCount, long highSeverityCount,
                                 long priceMovementCount, long volumeSignalCount, long volatilityCount) {
        this.totalEvents = totalEvents;
        this.unreadCount = unreadCount;
        this.highSeverityCount = highSeverityCount;
        this.priceMovementCount = priceMovementCount;
        this.volumeSignalCount = volumeSignalCount;
        this.volatilityCount = volatilityCount;
    }

    public long getTotalEvents() {
        return totalEvents;
    }

    public void setTotalEvents(long totalEvents) {
        this.totalEvents = totalEvents;
    }

    public long getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(long unreadCount) {
        this.unreadCount = unreadCount;
    }

    public long getHighSeverityCount() {
        return highSeverityCount;
    }

    public void setHighSeverityCount(long highSeverityCount) {
        this.highSeverityCount = highSeverityCount;
    }

    public long getPriceMovementCount() {
        return priceMovementCount;
    }

    public void setPriceMovementCount(long priceMovementCount) {
        this.priceMovementCount = priceMovementCount;
    }

    public long getVolumeSignalCount() {
        return volumeSignalCount;
    }

    public void setVolumeSignalCount(long volumeSignalCount) {
        this.volumeSignalCount = volumeSignalCount;
    }

    public long getVolatilityCount() {
        return volatilityCount;
    }

    public void setVolatilityCount(long volatilityCount) {
        this.volatilityCount = volatilityCount;
    }
}
