package com.portfolio.alert.dto;

import com.portfolio.alert.entity.EventSeverity;
import java.time.LocalDateTime;

/**
 * Response DTO for US12 user notification preferences.
 */
public class MarketEventPreferenceResponse {

    private String userId;
    private boolean priceMovementEnabled;
    private boolean volumeSpikeEnabled;
    private boolean volatilityEnabled;
    private EventSeverity minSeverity;
    private boolean inAppEnabled;
    private boolean emailEnabled;
    private boolean pushStreamEnabled;
    private int cooldownSeconds;
    private boolean portfolioOnly;
    private LocalDateTime updatedAt;

    public MarketEventPreferenceResponse() {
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
