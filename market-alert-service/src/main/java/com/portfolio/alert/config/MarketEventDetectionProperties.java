package com.portfolio.alert.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Configurable detection rules, rolling window sizes, and cooldown limits for US12 Market Event Detection.
 */
@Component
@ConfigurationProperties(prefix = "app.market-events")
public class MarketEventDetectionProperties {

    private int rollingWindowSize = 10;
    private int minPriceSamples = 2;
    private int minVolumeSamples = 3;
    private int minVolatilitySamples = 4;

    private BigDecimal priceLowPercent = new BigDecimal("0.25");
    private BigDecimal priceMediumPercent = new BigDecimal("0.40");
    private BigDecimal priceHighPercent = new BigDecimal("1.50");
    private BigDecimal priceCriticalPercent = new BigDecimal("3.00");

    private BigDecimal volumeMediumRatio = new BigDecimal("1.80");
    private BigDecimal volumeHighRatio = new BigDecimal("2.20");
    private BigDecimal volumeCriticalRatio = new BigDecimal("3.50");

    private BigDecimal volatilityMediumPercent = new BigDecimal("0.80");
    private BigDecimal volatilityHighPercent = new BigDecimal("1.50");
    private BigDecimal volatilityCriticalPercent = new BigDecimal("2.50");

    private int defaultCooldownSeconds = 60;
    private int maxStaleMinutes = 60;
    private int maxFutureSkewSeconds = 300;
    private long holdingsCacheTtlSeconds = 15;

    public int getRollingWindowSize() {
        return rollingWindowSize;
    }

    public void setRollingWindowSize(int rollingWindowSize) {
        this.rollingWindowSize = Math.max(3, rollingWindowSize);
    }

    public int getMinPriceSamples() {
        return minPriceSamples;
    }

    public void setMinPriceSamples(int minPriceSamples) {
        this.minPriceSamples = Math.max(1, minPriceSamples);
    }

    public int getMinVolumeSamples() {
        return minVolumeSamples;
    }

    public void setMinVolumeSamples(int minVolumeSamples) {
        this.minVolumeSamples = Math.max(2, minVolumeSamples);
    }

    public int getMinVolatilitySamples() {
        return minVolatilitySamples;
    }

    public void setMinVolatilitySamples(int minVolatilitySamples) {
        this.minVolatilitySamples = Math.max(3, minVolatilitySamples);
    }

    public BigDecimal getPriceLowPercent() {
        return priceLowPercent;
    }

    public void setPriceLowPercent(BigDecimal priceLowPercent) {
        this.priceLowPercent = priceLowPercent;
    }

    public BigDecimal getPriceMediumPercent() {
        return priceMediumPercent;
    }

    public void setPriceMediumPercent(BigDecimal priceMediumPercent) {
        this.priceMediumPercent = priceMediumPercent;
    }

    public BigDecimal getPriceHighPercent() {
        return priceHighPercent;
    }

    public void setPriceHighPercent(BigDecimal priceHighPercent) {
        this.priceHighPercent = priceHighPercent;
    }

    public BigDecimal getPriceCriticalPercent() {
        return priceCriticalPercent;
    }

    public void setPriceCriticalPercent(BigDecimal priceCriticalPercent) {
        this.priceCriticalPercent = priceCriticalPercent;
    }

    public BigDecimal getVolumeMediumRatio() {
        return volumeMediumRatio;
    }

    public void setVolumeMediumRatio(BigDecimal volumeMediumRatio) {
        this.volumeMediumRatio = volumeMediumRatio;
    }

    public BigDecimal getVolumeHighRatio() {
        return volumeHighRatio;
    }

    public void setVolumeHighRatio(BigDecimal volumeHighRatio) {
        this.volumeHighRatio = volumeHighRatio;
    }

    public BigDecimal getVolumeCriticalRatio() {
        return volumeCriticalRatio;
    }

    public void setVolumeCriticalRatio(BigDecimal volumeCriticalRatio) {
        this.volumeCriticalRatio = volumeCriticalRatio;
    }

    public BigDecimal getVolatilityMediumPercent() {
        return volatilityMediumPercent;
    }

    public void setVolatilityMediumPercent(BigDecimal volatilityMediumPercent) {
        this.volatilityMediumPercent = volatilityMediumPercent;
    }

    public BigDecimal getVolatilityHighPercent() {
        return volatilityHighPercent;
    }

    public void setVolatilityHighPercent(BigDecimal volatilityHighPercent) {
        this.volatilityHighPercent = volatilityHighPercent;
    }

    public BigDecimal getVolatilityCriticalPercent() {
        return volatilityCriticalPercent;
    }

    public void setVolatilityCriticalPercent(BigDecimal volatilityCriticalPercent) {
        this.volatilityCriticalPercent = volatilityCriticalPercent;
    }

    public int getDefaultCooldownSeconds() {
        return defaultCooldownSeconds;
    }

    public void setDefaultCooldownSeconds(int defaultCooldownSeconds) {
        this.defaultCooldownSeconds = Math.max(0, defaultCooldownSeconds);
    }

    public int getMaxStaleMinutes() {
        return maxStaleMinutes;
    }

    public void setMaxStaleMinutes(int maxStaleMinutes) {
        this.maxStaleMinutes = Math.max(1, maxStaleMinutes);
    }

    public int getMaxFutureSkewSeconds() {
        return maxFutureSkewSeconds;
    }

    public void setMaxFutureSkewSeconds(int maxFutureSkewSeconds) {
        this.maxFutureSkewSeconds = Math.max(0, maxFutureSkewSeconds);
    }

    public long getHoldingsCacheTtlSeconds() {
        return holdingsCacheTtlSeconds;
    }

    public void setHoldingsCacheTtlSeconds(long holdingsCacheTtlSeconds) {
        this.holdingsCacheTtlSeconds = Math.max(1L, holdingsCacheTtlSeconds);
    }
}
