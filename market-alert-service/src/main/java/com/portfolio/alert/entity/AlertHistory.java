package com.portfolio.alert.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Stores triggered alert rows (up to 2 rows per user + stock: UPPER and LOWER)
 * once an alert email has been dispatched, without altering alert_thresholds.
 */
@Entity
@Table(
    name = "alert_history",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_alert_history_user_stock_type",
            columnNames = {"user_id", "stock_id", "alert_type"}
        )
    },
    indexes = {
        @Index(name = "idx_alert_history_user_id", columnList = "user_id"),
        @Index(name = "idx_alert_history_threshold_id", columnList = "threshold_id")
    }
)
public class AlertHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * References alert_thresholds.id (kept nullable so deleting parent threshold preserves history).
     */
    @Column(name = "threshold_id")
    private Long thresholdId;

    @Column(name = "user_id", nullable = false, length = 150)
    private String userId;

    @Column(name = "stock_id", nullable = false)
    private Long stockId;

    @Column(name = "ticker_symbol", nullable = false, length = 30)
    private String tickerSymbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, length = 20)
    private AlertType alertType;

    @Column(name = "threshold_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal thresholdPercent;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "TRIGGERED";

    @Column(name = "triggered_price", precision = 12, scale = 2)
    private BigDecimal triggeredPrice;

    @Column(name = "buy_price", precision = 12, scale = 2)
    private BigDecimal buyPrice;

    @Column(name = "quantity")
    private Integer quantity;

    @Column(name = "current_valuation", precision = 14, scale = 2)
    private BigDecimal currentValuation;

    @Column(name = "gain_or_loss_amount", precision = 14, scale = 2)
    private BigDecimal gainOrLossAmount;

    @Column(name = "gain_or_loss_percent", precision = 8, scale = 2)
    private BigDecimal gainOrLossPercent;

    @Column(name = "triggered_at", nullable = false)
    private LocalDateTime triggeredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public AlertHistory() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.triggeredAt == null) {
            this.triggeredAt = now;
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "TRIGGERED";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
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
