package com.portfolio.alert.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * RabbitMQ event published whenever a live stock price crosses an ACTIVE user threshold.
 */
public class ThresholdAlertEvent {

    private String eventId;
    private Long thresholdId;
    private String userId;
    private String recipientEmail;
    private Long stockId;
    private String tickerSymbol;
    private String companyName;
    private Integer quantity;
    private BigDecimal buyPrice;
    private BigDecimal currentPrice;
    private BigDecimal currentValuation;
    private BigDecimal gainOrLossAmount;
    private BigDecimal gainOrLossPercent;
    private String breachType;
    private BigDecimal thresholdLimitPercent;
    private BigDecimal targetPrice;
    private String alertMessage;
    private LocalDateTime triggeredAt;

    public ThresholdAlertEvent() {
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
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

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public void setRecipientEmail(String recipientEmail) {
        this.recipientEmail = recipientEmail;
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

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getBuyPrice() {
        return buyPrice;
    }

    public void setBuyPrice(BigDecimal buyPrice) {
        this.buyPrice = buyPrice;
    }

    public BigDecimal getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(BigDecimal currentPrice) {
        this.currentPrice = currentPrice;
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

    public String getBreachType() {
        return breachType;
    }

    public void setBreachType(String breachType) {
        this.breachType = breachType;
    }

    public BigDecimal getThresholdLimitPercent() {
        return thresholdLimitPercent;
    }

    public void setThresholdLimitPercent(BigDecimal thresholdLimitPercent) {
        this.thresholdLimitPercent = thresholdLimitPercent;
    }

    public BigDecimal getTargetPrice() {
        return targetPrice;
    }

    public void setTargetPrice(BigDecimal targetPrice) {
        this.targetPrice = targetPrice;
    }

    public String getAlertMessage() {
        return alertMessage;
    }

    public void setAlertMessage(String alertMessage) {
        this.alertMessage = alertMessage;
    }

    public LocalDateTime getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(LocalDateTime triggeredAt) {
        this.triggeredAt = triggeredAt;
    }
}
