package com.portfolio.alert.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public class UpdateThresholdRequest {

    @NotNull(message = "Upper threshold percentage is required")
    @DecimalMin(value = "0.01", message = "Upper threshold must be greater than 0% (positive movement)")
    @DecimalMax(value = "500.00", message = "Upper threshold cannot exceed 500%")
    private BigDecimal upperThresholdPercent;

    @NotNull(message = "Lower threshold percentage is required")
    @DecimalMin(value = "-100.00", message = "Lower threshold cannot drop below -100%")
    @DecimalMax(value = "-0.01", message = "Lower threshold must be less than 0% (negative movement)")
    private BigDecimal lowerThresholdPercent;

    public UpdateThresholdRequest() {
    }

    public UpdateThresholdRequest(BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent) {
        this.upperThresholdPercent = upperThresholdPercent;
        this.lowerThresholdPercent = lowerThresholdPercent;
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
