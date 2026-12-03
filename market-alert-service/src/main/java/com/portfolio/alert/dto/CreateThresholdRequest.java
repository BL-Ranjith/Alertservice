package com.portfolio.alert.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public class CreateThresholdRequest {

    @NotBlank(message = "User ID must not be blank")
    @Size(max = 150, message = "User ID cannot exceed 150 characters")
    private String userId;

    @NotNull(message = "Stock ID is required")
    @Positive(message = "Stock ID must be a positive number")
    private Long stockId;

    @NotBlank(message = "Ticker symbol must not be blank")
    @Size(max = 30, message = "Ticker symbol cannot exceed 30 characters")
    private String tickerSymbol;

    @DecimalMin(value = "0.00", message = "Upper threshold must be >= 0% (0 means disabled)")
    @DecimalMax(value = "500.00", message = "Upper threshold cannot exceed 500%")
    private BigDecimal upperThresholdPercent;

    @DecimalMin(value = "-100.00", message = "Lower threshold cannot exceed 100%")
    @DecimalMax(value = "100.00", message = "Lower threshold cannot exceed 100%")
    private BigDecimal lowerThresholdPercent;

    public CreateThresholdRequest() {
    }

    public CreateThresholdRequest(String userId, Long stockId, String tickerSymbol,
                                  BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent) {
        this.userId = userId;
        this.stockId = stockId;
        this.tickerSymbol = tickerSymbol;
        this.upperThresholdPercent = upperThresholdPercent;
        this.lowerThresholdPercent = lowerThresholdPercent;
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
}
