package com.portfolio.alert.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA Entity for US8 alert thresholds.
 * Aligned with existing schemas:
 * - users / holdings: user_id VARCHAR(150)
 * - stocks / holdings: stock_id BIGINT, ticker_symbol VARCHAR(30)
 */
@Entity
@Table(
    name = "alert_thresholds",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_stock_threshold", columnNames = {"user_id", "stock_id"})
    },
    indexes = {
        @Index(name = "idx_threshold_stock_id", columnList = "stock_id"),
        @Index(name = "idx_threshold_ticker", columnList = "ticker_symbol")
    }
)
public class AlertThreshold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Matches holdings.user_id (VARCHAR(150)) / users.email (VARCHAR(150)).
     */
    @Column(name = "user_id", nullable = false, length = 150)
    private String userId;

    /**
     * Matches holdings.stock_id (BIGINT) / stocks.id (BIGINT).
     */
    @Column(name = "stock_id", nullable = false)
    private Long stockId;

    /**
     * Matches stocks.ticker_symbol (VARCHAR(30)).
     */
    @Column(name = "ticker_symbol", nullable = false, length = 30)
    private String tickerSymbol;

    /**
     * Upper threshold percentage relative to stock price (0.00 = not set / disabled).
     */
    @Column(name = "upper_threshold_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal upperThresholdPercent = new BigDecimal("0.00");

    /**
     * Lower threshold percentage relative to stock price (0.00 = not set / disabled).
     */
    @Column(name = "lower_threshold_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal lowerThresholdPercent = new BigDecimal("0.00");

    /**
     * Threshold status (`ACTIVE` when created; frontend can switch to `INACTIVE` or back to `ACTIVE`).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ThresholdStatus status = ThresholdStatus.ACTIVE;

    /**
     * Tracks whether the upper threshold breach email has already been sent for the current configuration (0 = not sent, 1 = sent).
     */
    @Column(name = "upper_alert_sent", nullable = false)
    private Boolean upperAlertSent = false;

    /**
     * Tracks whether the lower threshold breach email has already been sent for the current configuration (0 = not sent, 1 = sent).
     */
    @Column(name = "lower_alert_sent", nullable = false)
    private Boolean lowerAlertSent = false;

    @Column(name = "last_alerted_at")
    private LocalDateTime lastAlertedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public AlertThreshold() {
    }

    public AlertThreshold(Long id, String userId, Long stockId, String tickerSymbol,
                          BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent,
                          LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, userId, stockId, tickerSymbol, upperThresholdPercent, lowerThresholdPercent,
                ThresholdStatus.ACTIVE, createdAt, updatedAt);
    }

    public AlertThreshold(Long id, String userId, Long stockId, String tickerSymbol,
                          BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent,
                          ThresholdStatus status, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.userId = userId;
        this.stockId = stockId;
        this.tickerSymbol = tickerSymbol;
        this.upperThresholdPercent = upperThresholdPercent;
        this.lowerThresholdPercent = lowerThresholdPercent;
        this.status = status != null ? status : ThresholdStatus.ACTIVE;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ThresholdStatus.ACTIVE;
        }
        if (this.upperAlertSent == null) {
            this.upperAlertSent = false;
        }
        if (this.lowerAlertSent == null) {
            this.lowerAlertSent = false;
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

    public boolean isUpperAlertSent() {
        return Boolean.TRUE.equals(upperAlertSent);
    }

    public void setUpperAlertSent(boolean upperAlertSent) {
        this.upperAlertSent = upperAlertSent;
    }

    public boolean isLowerAlertSent() {
        return Boolean.TRUE.equals(lowerAlertSent);
    }

    public void setLowerAlertSent(boolean lowerAlertSent) {
        this.lowerAlertSent = lowerAlertSent;
    }

    public LocalDateTime getLastAlertedAt() {
        return lastAlertedAt;
    }

    public void setLastAlertedAt(LocalDateTime lastAlertedAt) {
        this.lastAlertedAt = lastAlertedAt;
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

    @Override
    public String toString() {
        return "AlertThreshold{" +
                "id=" + id +
                ", userId='" + userId + '\'' +
                ", stockId=" + stockId +
                ", tickerSymbol='" + tickerSymbol + '\'' +
                ", upperThresholdPercent=" + upperThresholdPercent +
                ", lowerThresholdPercent=" + lowerThresholdPercent +
                ", status=" + status +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
