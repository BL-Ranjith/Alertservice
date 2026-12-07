package com.portfolio.alert.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTO for live stock price queries and Kafka test publish confirmation.
 */
public class LivePriceResponse {

    private String message;
    private String tickerSymbol;
    private Long stockId;
    private BigDecimal currentPrice;
    private LocalDateTime eventTimestamp;
    private LocalDateTime updatedAt;

    public LivePriceResponse() {
    }

    public LivePriceResponse(String message, String tickerSymbol, Long stockId, BigDecimal currentPrice,
                             LocalDateTime eventTimestamp, LocalDateTime updatedAt) {
        this.message = message;
        this.tickerSymbol = tickerSymbol;
        this.stockId = stockId;
        this.currentPrice = currentPrice;
        this.eventTimestamp = eventTimestamp;
        this.updatedAt = updatedAt;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getTickerSymbol() {
        return tickerSymbol;
    }

    public void setTickerSymbol(String tickerSymbol) {
        this.tickerSymbol = tickerSymbol;
    }

    public Long getStockId() {
        return stockId;
    }

    public void setStockId(Long stockId) {
        this.stockId = stockId;
    }

    public BigDecimal getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(BigDecimal currentPrice) {
        this.currentPrice = currentPrice;
    }

    public LocalDateTime getEventTimestamp() {
        return eventTimestamp;
    }

    public void setEventTimestamp(LocalDateTime eventTimestamp) {
        this.eventTimestamp = eventTimestamp;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
