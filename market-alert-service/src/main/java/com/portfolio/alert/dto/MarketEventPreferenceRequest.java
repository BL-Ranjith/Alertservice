package com.portfolio.alert.dto;

import com.portfolio.alert.entity.EventSeverity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Request DTO to configure US12 market event categories, severity levels, and notification channels.
 */
public class MarketEventPreferenceRequest {

    private Boolean priceMovementEnabled;
    private Boolean volumeSpikeEnabled;
    private Boolean volatilityEnabled;
    private EventSeverity minSeverity;
    private Boolean inAppEnabled;
    private Boolean emailEnabled;
    private Boolean pushStreamEnabled;

    @Min(value = 0, message = "Cooldown seconds must be at least 0")
    @Max(value = 86400, message = "Cooldown seconds must not exceed 86400")
    private Integer cooldownSeconds;

    private Boolean portfolioOnly;

    public MarketEventPreferenceRequest() {
    }

    public Boolean getPriceMovementEnabled() {
        return priceMovementEnabled;
    }

    public void setPriceMovementEnabled(Boolean priceMovementEnabled) {
        this.priceMovementEnabled = priceMovementEnabled;
    }

    public Boolean getVolumeSpikeEnabled() {
        return volumeSpikeEnabled;
    }

    public void setVolumeSpikeEnabled(Boolean volumeSpikeEnabled) {
        this.volumeSpikeEnabled = volumeSpikeEnabled;
    }

    public Boolean getVolatilityEnabled() {
        return volatilityEnabled;
    }

    public void setVolatilityEnabled(Boolean volatilityEnabled) {
        this.volatilityEnabled = volatilityEnabled;
    }

    public EventSeverity getMinSeverity() {
        return minSeverity;
    }

    public void setMinSeverity(EventSeverity minSeverity) {
        this.minSeverity = minSeverity;
    }

    public Boolean getInAppEnabled() {
        return inAppEnabled;
    }

    public void setInAppEnabled(Boolean inAppEnabled) {
        this.inAppEnabled = inAppEnabled;
    }

    public Boolean getEmailEnabled() {
        return emailEnabled;
    }

    public void setEmailEnabled(Boolean emailEnabled) {
        this.emailEnabled = emailEnabled;
    }

    public Boolean getPushStreamEnabled() {
        return pushStreamEnabled;
    }

    public void setPushStreamEnabled(Boolean pushStreamEnabled) {
        this.pushStreamEnabled = pushStreamEnabled;
    }

    public Integer getCooldownSeconds() {
        return cooldownSeconds;
    }

    public void setCooldownSeconds(Integer cooldownSeconds) {
        this.cooldownSeconds = cooldownSeconds;
    }

    public Boolean getPortfolioOnly() {
        return portfolioOnly;
    }

    public void setPortfolioOnly(Boolean portfolioOnly) {
        this.portfolioOnly = portfolioOnly;
    }
}
