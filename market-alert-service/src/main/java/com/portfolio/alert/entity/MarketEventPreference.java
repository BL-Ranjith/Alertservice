package com.portfolio.alert.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Per-user notification preferences for US12 intelligent market event alerts.
 */
@Entity
@Table(name = "market_event_preferences")
public class MarketEventPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true, length = 150)
    private String userId;

    @Column(name = "price_movement_enabled", nullable = false)
    private boolean priceMovementEnabled = true;

    @Column(name = "volume_spike_enabled", nullable = false)
    private boolean volumeSpikeEnabled = true;

    @Column(name = "volatility_enabled", nullable = false)
    private boolean volatilityEnabled = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "min_severity", nullable = false, length = 20)
    private EventSeverity minSeverity = EventSeverity.LOW;

    @Column(name = "in_app_enabled", nullable = false)
    private boolean inAppEnabled = true;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled = false;

    @Column(name = "push_stream_enabled", nullable = false)
    private boolean pushStreamEnabled = true;

    @Column(name = "cooldown_seconds", nullable = false)
    private int cooldownSeconds = 60;

    @Column(name = "portfolio_only", nullable = false)
    private boolean portfolioOnly = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public MarketEventPreference() {
    }

    public MarketEventPreference(String userId) {
        this.userId = userId;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.minSeverity == null) {
            this.minSeverity = EventSeverity.LOW;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isCategoryEnabled(MarketEventCategory category) {
        if (category == null) {
            return false;
        }
        return switch (category) {
            case PRICE_MOVEMENT -> priceMovementEnabled;
            case VOLUME_SPIKE -> volumeSpikeEnabled;
            case VOLATILITY -> volatilityEnabled;
        };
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

    public boolean isPriceMovementEnabled() {
        return priceMovementEnabled;
    }

    public void setPriceMovementEnabled(boolean priceMovementEnabled) {
        this.priceMovementEnabled = priceMovementEnabled;
    }

    public boolean isVolumeSpikeEnabled() {
        return volumeSpikeEnabled;
    }

    public void setVolumeSpikeEnabled(boolean volumeSpikeEnabled) {
        this.volumeSpikeEnabled = volumeSpikeEnabled;
    }

    public boolean isVolatilityEnabled() {
        return volatilityEnabled;
    }

    public void setVolatilityEnabled(boolean volatilityEnabled) {
        this.volatilityEnabled = volatilityEnabled;
    }

    public EventSeverity getMinSeverity() {
        return minSeverity;
    }

    public void setMinSeverity(EventSeverity minSeverity) {
        this.minSeverity = minSeverity;
    }

    public boolean isInAppEnabled() {
        return inAppEnabled;
    }

    public void setInAppEnabled(boolean inAppEnabled) {
        this.inAppEnabled = inAppEnabled;
    }

    public boolean isEmailEnabled() {
        return emailEnabled;
    }

    public void setEmailEnabled(boolean emailEnabled) {
        this.emailEnabled = emailEnabled;
    }

    public boolean isPushStreamEnabled() {
        return pushStreamEnabled;
    }

    public void setPushStreamEnabled(boolean pushStreamEnabled) {
        this.pushStreamEnabled = pushStreamEnabled;
    }

    public int getCooldownSeconds() {
        return cooldownSeconds;
    }

    public void setCooldownSeconds(int cooldownSeconds) {
        this.cooldownSeconds = cooldownSeconds;
    }

    public boolean isPortfolioOnly() {
        return portfolioOnly;
    }

    public void setPortfolioOnly(boolean portfolioOnly) {
        this.portfolioOnly = portfolioOnly;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
