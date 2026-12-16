package com.portfolio.alert.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA Entity persisting detected unusual market activity events (`market_events` table) for US12.
 */
@Entity
@Table(
        name = "market_events",
        indexes = {
                @Index(name = "idx_market_events_user_cleared_time", columnList = "user_id, is_cleared, detected_at"),
                @Index(name = "idx_market_events_user_ticker_cat", columnList = "user_id, ticker_symbol, category, severity")
        }
)
public class MarketEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_key", nullable = false, length = 100)
    private String eventKey;

    @Column(name = "user_id", nullable = false, length = 150)
    private String userId;

    @Column(name = "ticker_symbol", nullable = false, length = 30)
    private String tickerSymbol;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(name = "stock_id")
    private Long stockId;

    @Column(name = "holding_id")
    private Long holdingId;

    @Column(name = "portfolio_linked", nullable = false)
    private boolean portfolioLinked;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private MarketEventCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private MarketEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private EventSeverity severity;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "observed_value", precision = 18, scale = 4)
    private BigDecimal observedValue;

    @Column(name = "baseline_value", precision = 18, scale = 4)
    private BigDecimal baselineValue;

    @Column(name = "deviation_percent", precision = 12, scale = 2)
    private BigDecimal deviationPercent;

    @Column(name = "metric_unit", length = 20)
    private String metricUnit;

    @Column(name = "current_price", precision = 15, scale = 2)
    private BigDecimal currentPrice;

    @Column(name = "volume")
    private Long volume;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MarketEventStatus status = MarketEventStatus.UNREAD;

    @Column(name = "is_cleared", nullable = false)
    private Boolean isCleared = false;

    @Column(name = "in_app_notified", nullable = false)
    private Boolean inAppNotified = true;

    @Column(name = "email_sent", nullable = false)
    private Boolean emailSent = false;

    @Column(name = "notification_status", length = 40)
    private String notificationStatus = "IN_APP_SENT";

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MarketEvent() {
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.detectedAt == null) {
            this.detectedAt = now;
        }
        if (this.status == null) {
            this.status = MarketEventStatus.UNREAD;
        }
        if (this.isCleared == null) {
            this.isCleared = false;
        }
        if (this.inAppNotified == null) {
            this.inAppNotified = true;
        }
        if (this.emailSent == null) {
            this.emailSent = false;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEventKey() {
        return eventKey;
    }

    public void setEventKey(String eventKey) {
        this.eventKey = eventKey;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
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

    public Long getStockId() {
        return stockId;
    }

    public void setStockId(Long stockId) {
        this.stockId = stockId;
    }

    public Long getHoldingId() {
        return holdingId;
    }

    public void setHoldingId(Long holdingId) {
        this.holdingId = holdingId;
    }

    public boolean isPortfolioLinked() {
        return portfolioLinked;
    }

    public void setPortfolioLinked(boolean portfolioLinked) {
        this.portfolioLinked = portfolioLinked;
    }

    public MarketEventCategory getCategory() {
        return category;
    }

    public void setCategory(MarketEventCategory category) {
        this.category = category;
    }

    public MarketEventType getEventType() {
        return eventType;
    }

    public void setEventType(MarketEventType eventType) {
        this.eventType = eventType;
    }

    public EventSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(EventSeverity severity) {
        this.severity = severity;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getObservedValue() {
        return observedValue;
    }

    public void setObservedValue(BigDecimal observedValue) {
        this.observedValue = observedValue;
    }

    public BigDecimal getBaselineValue() {
        return baselineValue;
    }

    public void setBaselineValue(BigDecimal baselineValue) {
        this.baselineValue = baselineValue;
    }

    public BigDecimal getDeviationPercent() {
        return deviationPercent;
    }

    public void setDeviationPercent(BigDecimal deviationPercent) {
        this.deviationPercent = deviationPercent;
    }

    public String getMetricUnit() {
        return metricUnit;
    }

    public void setMetricUnit(String metricUnit) {
        this.metricUnit = metricUnit;
    }

    public BigDecimal getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(BigDecimal currentPrice) {
        this.currentPrice = currentPrice;
    }

    public Long getVolume() {
        return volume;
    }

    public void setVolume(Long volume) {
        this.volume = volume;
    }

    public MarketEventStatus getStatus() {
        return status;
    }

    public void setStatus(MarketEventStatus status) {
        this.status = status;
    }

    public boolean isCleared() {
        return Boolean.TRUE.equals(isCleared);
    }

    public void setIsCleared(Boolean cleared) {
        isCleared = cleared != null ? cleared : false;
    }

    public boolean isInAppNotified() {
        return Boolean.TRUE.equals(inAppNotified);
    }

    public void setInAppNotified(Boolean inAppNotified) {
        this.inAppNotified = inAppNotified != null ? inAppNotified : false;
    }

    public boolean isEmailSent() {
        return Boolean.TRUE.equals(emailSent);
    }

    public void setEmailSent(Boolean emailSent) {
        this.emailSent = emailSent != null ? emailSent : false;
    }

    public String getNotificationStatus() {
        return notificationStatus;
    }

    public void setNotificationStatus(String notificationStatus) {
        this.notificationStatus = notificationStatus;
    }

    public LocalDateTime getDetectedAt() {
        return detectedAt;
    }

    public void setDetectedAt(LocalDateTime detectedAt) {
        this.detectedAt = detectedAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }

    public LocalDateTime getAcknowledgedAt() {
        return acknowledgedAt;
    }

    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) {
        this.acknowledgedAt = acknowledgedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
