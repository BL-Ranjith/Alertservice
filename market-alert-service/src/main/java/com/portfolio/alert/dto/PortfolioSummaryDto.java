package com.portfolio.alert.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Overall real-time portfolio valuation and gain/loss response DTO (US9).
 */
public class PortfolioSummaryDto {

    private String message;
    private String userId;
    private int totalStocksCount;
    private int totalQuantity;
    private BigDecimal totalInvestedAmount;
    private BigDecimal overallCurrentValuation;
    private BigDecimal overallGainOrLossAmount;
    private BigDecimal overallGainOrLossPercent;
    private String overallPerformanceStatus;
    private long thresholdsCrossedCount;
    private LocalDateTime evaluatedAt;
    private List<StockValuationDto> stocks;

    public PortfolioSummaryDto() {
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public int getTotalStocksCount() {
        return totalStocksCount;
    }

    public void setTotalStocksCount(int totalStocksCount) {
        this.totalStocksCount = totalStocksCount;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(int totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public BigDecimal getTotalInvestedAmount() {
        return totalInvestedAmount;
    }

    public void setTotalInvestedAmount(BigDecimal totalInvestedAmount) {
        this.totalInvestedAmount = totalInvestedAmount;
    }

    public BigDecimal getOverallCurrentValuation() {
        return overallCurrentValuation;
    }

    public void setOverallCurrentValuation(BigDecimal overallCurrentValuation) {
        this.overallCurrentValuation = overallCurrentValuation;
    }

    public BigDecimal getOverallGainOrLossAmount() {
        return overallGainOrLossAmount;
    }

    public void setOverallGainOrLossAmount(BigDecimal overallGainOrLossAmount) {
        this.overallGainOrLossAmount = overallGainOrLossAmount;
    }

    public BigDecimal getOverallGainOrLossPercent() {
        return overallGainOrLossPercent;
    }

    public void setOverallGainOrLossPercent(BigDecimal overallGainOrLossPercent) {
        this.overallGainOrLossPercent = overallGainOrLossPercent;
    }

    public String getOverallPerformanceStatus() {
        return overallPerformanceStatus;
    }

    public void setOverallPerformanceStatus(String overallPerformanceStatus) {
        this.overallPerformanceStatus = overallPerformanceStatus;
    }

    public long getThresholdsCrossedCount() {
        return thresholdsCrossedCount;
    }

    public void setThresholdsCrossedCount(long thresholdsCrossedCount) {
        this.thresholdsCrossedCount = thresholdsCrossedCount;
    }

    public LocalDateTime getEvaluatedAt() {
        return evaluatedAt;
    }

    public void setEvaluatedAt(LocalDateTime evaluatedAt) {
        this.evaluatedAt = evaluatedAt;
    }

    public List<StockValuationDto> getStocks() {
        return stocks;
    }

    public void setStocks(List<StockValuationDto> stocks) {
        this.stocks = stocks;
    }
}
