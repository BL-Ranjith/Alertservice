package com.portfolio.alert.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public class CreateThresholdRequest {

    @NotBlank(message = "User ID must not be blank")
    private String userId;

    @NotBlank(message = "Stock symbol must not be blank")
    private String stockSymbol;

    @NotNull(message = "Upper threshold percentage is required")
    @DecimalMin(value = "0.01", message = "Upper threshold must be greater than 0% (positive movement)")
    @DecimalMax(value = "500.00", message = "Upper threshold cannot exceed 500%")
    private BigDecimal upperThresholdPercent;

    @NotNull(message = "Lower threshold percentage is required")
    @DecimalMin(value = "-100.00", message = "Lower threshold cannot drop below -100%")
    @DecimalMax(value = "-0.01", message = "Lower threshold must be less than 0% (negative movement)")
    private BigDecimal lowerThresholdPercent;

    public CreateThresholdRequest() {
    }

    public CreateThresholdRequest(String userId, String stockSymbol, BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent) {
        this.userId = userId;
        this.stockSymbol = stockSymbol;
        this.upperThresholdPercent = upperThresholdPercent;
        this.lowerThresholdPercent = lowerThresholdPercent;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getStockSymbol() {
        return stockSymbol;
    }

    public void setStockSymbol(String stockSymbol) {
        this.stockSymbol = stockSymbol;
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
