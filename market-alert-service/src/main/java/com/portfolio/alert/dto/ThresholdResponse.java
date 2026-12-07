package com.portfolio.alert.dto;

import com.portfolio.alert.entity.ThresholdStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ThresholdResponse {
    private String message;
    private Long id;
    private String userId;
    private Long stockId;
    private String tickerSymbol;
    private BigDecimal upperThresholdPercent;
    private BigDecimal lowerThresholdPercent;
    private ThresholdStatus status;
    private boolean upperAlertEnabled;
    private boolean lowerAlertEnabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ThresholdResponse() {
    }

    public ThresholdResponse(String message, Long id, String userId, Long stockId, String tickerSymbol,
                             BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent,
                             boolean upperAlertEnabled, boolean lowerAlertEnabled,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(message, id, userId, stockId, tickerSymbol, upperThresholdPercent, lowerThresholdPercent,
                ThresholdStatus.ACTIVE, upperAlertEnabled, lowerAlertEnabled, createdAt, updatedAt);
    }

    public ThresholdResponse(String message, Long id, String userId, Long stockId, String tickerSymbol,
                             BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent,
                             ThresholdStatus status, boolean upperAlertEnabled, boolean lowerAlertEnabled,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.message = message;
        this.id = id;
        this.userId = userId;
        this.stockId = stockId;
        this.tickerSymbol = tickerSymbol;
        this.upperThresholdPercent = upperThresholdPercent;
        this.lowerThresholdPercent = lowerThresholdPercent;
        this.status = status;
        this.upperAlertEnabled = upperAlertEnabled;
        this.lowerAlertEnabled = lowerAlertEnabled;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public BigDecimal getUpperThresholdPercent() {
        return upperThresholdPercent;
    }

    public void setUpperThresholdPercent(BigDecimal upperThresholdPercent) {
        this.upperThresholdPercent = upperThresholdPercent;
    }

    public BigDecimal getLowerThresholdPercent() {
        return lowerThresholdPercent;
    }

    public void setLowerThresholdPercent(BigDecimal lowerThresholdPercent) {
        this.lowerThresholdPercent = lowerThresholdPercent;
    }

    public ThresholdStatus getStatus() {
        return status;
    }

    public void setStatus(ThresholdStatus status) {
        this.status = status;
    }

    public boolean isUpperAlertEnabled() {
        return upperAlertEnabled;
    }

    public void setUpperAlertEnabled(boolean upperAlertEnabled) {
        this.upperAlertEnabled = upperAlertEnabled;
    }

    public boolean isLowerAlertEnabled() {
        return lowerAlertEnabled;
    }

    public void setLowerAlertEnabled(boolean lowerAlertEnabled) {
        this.lowerAlertEnabled = lowerAlertEnabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
