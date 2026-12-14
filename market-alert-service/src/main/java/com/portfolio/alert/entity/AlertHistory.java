package com.portfolio.alert.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA Entity for US10 triggered alert history records (`alert_history` table).
 * Stores each triggered/dispatched alert separately from `alert_thresholds`,
 * with `is_cleared` (0/false = visible in Alert History [default], 1/true = cleared/hidden).
 */
@Entity
@Table(
    name = "alert_history",
    indexes = {
        @Index(name = "idx_alert_history_user_cleared_time", columnList = "user_id, is_cleared, triggered_at"),
        @Index(name = "idx_alert_history_user_ticker_type", columnList = "user_id, ticker_symbol, alert_type, is_cleared")
    }
)
public class AlertHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", length = 100)
    private String eventId;

    @Column(name = "threshold_id")
    private Long thresholdId;

    @Column(name = "user_id", nullable = false, length = 150)
    private String userId;

    @Column(name = "stock_id")
    private Long stockId;

    @Column(name = "ticker_symbol", nullable = false, length = 30)
    private String tickerSymbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, length = 20)
    private AlertType alertType;

    @Column(name = "alert_type_label", length = 50)
    private String alertTypeLabel;

    @Column(name = "threshold_percent", precision = 8, scale = 2)
    private BigDecimal thresholdPercent;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "DISPATCHED";

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "triggered_price", precision = 15, scale = 2)
    private BigDecimal triggeredPrice;

    @Column(name = "buy_price", precision = 15, scale = 2)
    private BigDecimal buyPrice;

    @Column(name = "quantity")
    private Integer quantity;

    @Column(name = "current_valuation", precision = 18, scale = 2)
    private BigDecimal currentValuation;

    @Column(name = "gain_or_loss_amount", precision = 18, scale = 2)
    private BigDecimal gainOrLossAmount;

    @Column(name = "gain_or_loss_percent", precision = 12, scale = 2)
    private BigDecimal gainOrLossPercent;

    /**
     * 0 (false) = visible in Alert History (default); 1 (true) = cleared by user.
     */
    @Column(name = "is_cleared", nullable = false)
    private Boolean isCleared = false;

    @Column(name = "triggered_at", nullable = false)
    private LocalDateTime triggeredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public AlertHistory() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.triggeredAt == null) {
            this.triggeredAt = now;
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "DISPATCHED";
        }
        if (this.isCleared == null) {
            this.isCleared = false;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public boolean isCleared() {
        return Boolean.TRUE.equals(isCleared);
    }

    public Boolean getIsCleared() {
        return isCleared;
    }

    public void setIsCleared(Boolean cleared) {
        this.isCleared = cleared != null && cleared;
    }

    public LocalDateTime getTriggeredAt() {
        return triggeredAt;
    }

    public void setTriggeredAt(LocalDateTime triggeredAt) {
        this.triggeredAt = triggeredAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
