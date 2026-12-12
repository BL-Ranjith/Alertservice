package com.portfolio.alert.dto;

import com.portfolio.alert.entity.AlertType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dispatched alert notification item displayed newest-first in the UI Dispatched Alerts History feed.
 */
public class AlertHistoryResponse {

    private Long id;
    private Long thresholdId;
    private String userId;
    private Long stockId;
    private String tickerSymbol;
    private AlertType alertType;
    private String alertTypeLabel;
    private BigDecimal thresholdPercent;
    private String status;
    private String message;
    private BigDecimal triggeredPrice;
    private BigDecimal buyPrice;
    private Integer quantity;
    private BigDecimal currentValuation;
    private BigDecimal gainOrLossAmount;
    private BigDecimal gainOrLossPercent;
    private LocalDateTime triggeredAt;
    private String displayTimestamp;
    private Boolean isCleared = false;

    public AlertHistoryResponse() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getThresholdId() {
        return thresholdId;
    }

    public void setThresholdId(Long thresholdId) {
        this.thresholdId = thresholdId;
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

    public AlertType getAlertType() {
        return alertType;
    }

    public void setAlertType(AlertType alertType) {
        this.alertType = alertType;
    }

    public String getAlertTypeLabel() {
        return alertTypeLabel;
    }

    public void setAlertTypeLabel(String alertTypeLabel) {
        this.alertTypeLabel = alertTypeLabel;
    }

    public BigDecimal getThresholdPercent() {
        return thresholdPercent;
    }

    public void setThresholdPercent(BigDecimal thresholdPercent) {
        this.thresholdPercent = thresholdPercent;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public BigDecimal getTriggeredPrice() {
        return triggeredPrice;
    }

    public void setTriggeredPrice(BigDecimal triggeredPrice) {
        this.triggeredPrice = triggeredPrice;
    }

    public BigDecimal getBuyPrice() {
        return buyPrice;
    }

    public void setBuyPrice(BigDecimal buyPrice) {
        this.buyPrice = buyPrice;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getCurrentValuation() {
        return currentValuation;
    }

    public void setCurrentValuation(BigDecimal currentValuation) {
        this.currentValuation = currentValuation;
    }

    public BigDecimal getGainOrLossAmount() {
        return gainOrLossAmount;
    }

    public void setGainOrLossAmount(BigDecimal gainOrLossAmount) {
        this.gainOrLossAmount = gainOrLossAmount;
    }

    public BigDecimal getGainOrLossPercent() {
        return gainOrLossPercent;
    }

    public void setGainOrLossPercent(BigDecimal gainOrLossPercent) {
        this.gainOrLossPercent = gainOrLossPercent;
    }

    public LocalDateTime getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(LocalDateTime triggeredAt) {
        this.triggeredAt = triggeredAt;
    }

    public String getDisplayTimestamp() {
        return displayTimestamp;
    }

    public void setDisplayTimestamp(String displayTimestamp) {
        this.displayTimestamp = displayTimestamp;
    }

    public Boolean getIsCleared() {
        return isCleared;
    }

    public void setIsCleared(Boolean isCleared) {
        this.isCleared = isCleared;
    }
}
