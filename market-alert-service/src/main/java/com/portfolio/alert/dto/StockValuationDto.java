package com.portfolio.alert.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Per-stock real-time valuation, gain/loss, and threshold status DTO (US9).
 */
public class StockValuationDto {

    private Long holdingId;
    private Long stockId;
    private String tickerSymbol;
    private String companyName;
    private String exchange;
    private String sector;
    private Integer quantity;
    private BigDecimal buyPrice;
    private BigDecimal currentPrice;
    private boolean livePriceAvailable;
    private String priceSource;
    private LocalDateTime priceTimestamp;
    private BigDecimal investedAmount;
    private BigDecimal currentValuation;
    private BigDecimal gainOrLossAmount;
    private BigDecimal gainOrLossPercent;
    private String performanceStatus;
    private BigDecimal upperThresholdPercent;
    private BigDecimal lowerThresholdPercent;
    private BigDecimal upperTargetPrice;
    private BigDecimal lowerTargetPrice;
    private boolean thresholdCrossed;
    private String thresholdStatus;
    private String thresholdMessage;

    public StockValuationDto() {
    }

    public Long getHoldingId() {
        return holdingId;
    }

    public void setHoldingId(Long holdingId) {
        this.holdingId = holdingId;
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

    public String getExchange() {
        return exchange;
    }

    public void setExchange(String exchange) {
        this.exchange = exchange;
    }

    public String getSector() {
        return sector;
    }

    public void setSector(String sector) {
        this.sector = sector;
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

    public boolean isLivePriceAvailable() {
        return livePriceAvailable;
    }

    public void setLivePriceAvailable(boolean livePriceAvailable) {
        this.livePriceAvailable = livePriceAvailable;
    }

    public String getPriceSource() {
        return priceSource;
    }

    public void setPriceSource(String priceSource) {
        this.priceSource = priceSource;
    }

    public LocalDateTime getPriceTimestamp() {
        return priceTimestamp;
    }

    public void setPriceTimestamp(LocalDateTime priceTimestamp) {
        this.priceTimestamp = priceTimestamp;
    }

    public BigDecimal getInvestedAmount() {
        return investedAmount;
    }

    public void setInvestedAmount(BigDecimal investedAmount) {
        this.investedAmount = investedAmount;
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

    public String getPerformanceStatus() {
        return performanceStatus;
    }

    public void setPerformanceStatus(String performanceStatus) {
        this.performanceStatus = performanceStatus;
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

    public BigDecimal getUpperTargetPrice() {
        return upperTargetPrice;
    }

    public void setUpperTargetPrice(BigDecimal upperTargetPrice) {
        this.upperTargetPrice = upperTargetPrice;
    }

    public BigDecimal getLowerTargetPrice() {
        return lowerTargetPrice;
    }

    public void setLowerTargetPrice(BigDecimal lowerTargetPrice) {
        this.lowerTargetPrice = lowerTargetPrice;
    }

    public boolean isThresholdCrossed() {
        return thresholdCrossed;
    }

    public void setThresholdCrossed(boolean thresholdCrossed) {
        this.thresholdCrossed = thresholdCrossed;
    }

    public String getThresholdStatus() {
        return thresholdStatus;
    }

    public void setThresholdStatus(String thresholdStatus) {
        this.thresholdStatus = thresholdStatus;
    }

    public String getThresholdMessage() {
        return thresholdMessage;
    }

    public void setThresholdMessage(String thresholdMessage) {
        this.thresholdMessage = thresholdMessage;
    }
}
