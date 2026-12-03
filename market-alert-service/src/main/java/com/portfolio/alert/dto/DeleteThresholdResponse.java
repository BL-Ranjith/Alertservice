package com.portfolio.alert.dto;

import java.time.LocalDateTime;

public class DeleteThresholdResponse {

    private String message;
    private Long deletedThresholdId;
    private String userId;
    private Long stockId;
    private String tickerSymbol;
    private LocalDateTime timestamp;

    public DeleteThresholdResponse() {
    }

    public DeleteThresholdResponse(String message, Long deletedThresholdId, String userId,
                                   Long stockId, String tickerSymbol, LocalDateTime timestamp) {
        this.message = message;
        this.deletedThresholdId = deletedThresholdId;
        this.userId = userId;
        this.stockId = stockId;
        this.tickerSymbol = tickerSymbol;
        this.timestamp = timestamp;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Long getDeletedThresholdId() {
        return deletedThresholdId;
    }

    public void setDeletedThresholdId(Long deletedThresholdId) {
        this.deletedThresholdId = deletedThresholdId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Long getStockId() {
        return stockId;
    }

    public void setStockId(Long stockId) {
        this.stockId = stockId;
    }

    public String getTickerSymbol() {
        return tickerSymbol;
    }

    public void setTickerSymbol(String tickerSymbol) {
        this.tickerSymbol = tickerSymbol;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
