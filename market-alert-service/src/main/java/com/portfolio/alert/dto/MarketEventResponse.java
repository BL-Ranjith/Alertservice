package com.portfolio.alert.dto;

import com.portfolio.alert.entity.EventSeverity;
import com.portfolio.alert.entity.MarketEventCategory;
import com.portfolio.alert.entity.MarketEventStatus;
import com.portfolio.alert.entity.MarketEventType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTO representing a single detected US12 market event.
 */
public class MarketEventResponse {

    private Long id;
    private String eventKey;
    private String userId;
    private String tickerSymbol;
    private String companyName;
    private Long stockId;
    private Long holdingId;
    private boolean portfolioLinked;
    private MarketEventCategory category;
    private String categoryLabel;
    private MarketEventType eventType;
    private EventSeverity severity;
    private String title;
    private String description;
    private BigDecimal observedValue;
    private BigDecimal baselineValue;
    private BigDecimal deviationPercent;
    private String metricUnit;
    private BigDecimal currentPrice;
    private Long volume;
    private MarketEventStatus status;
    private boolean read;
    private boolean acknowledged;
    private boolean inAppNotified;
    private boolean emailSent;
    private String notificationStatus;
    private LocalDateTime detectedAt;
    private String displayTimestamp;
    private LocalDateTime readAt;
    private LocalDateTime acknowledgedAt;

    public MarketEventResponse() {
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

    public String getCategoryLabel() {
        return categoryLabel;
    }

    public void setCategoryLabel(String categoryLabel) {
        this.categoryLabel = categoryLabel;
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

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public boolean isAcknowledged() {
        return acknowledged;
    }

    public void setAcknowledged(boolean acknowledged) {
        this.acknowledged = acknowledged;
    }

    public boolean isInAppNotified() {
        return inAppNotified;
    }

    public void setInAppNotified(boolean inAppNotified) {
        this.inAppNotified = inAppNotified;
    }

    public boolean isEmailSent() {
        return emailSent;
    }

    public void setEmailSent(boolean emailSent) {
        this.emailSent = emailSent;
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

    public String getDisplayTimestamp() {
        return displayTimestamp;
    }

    public void setDisplayTimestamp(String displayTimestamp) {
        this.displayTimestamp = displayTimestamp;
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
}
