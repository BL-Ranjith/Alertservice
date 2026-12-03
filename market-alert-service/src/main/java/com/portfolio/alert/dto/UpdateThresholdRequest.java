package com.portfolio.alert.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

public class UpdateThresholdRequest {

    @DecimalMin(value = "0.00", message = "Upper threshold must be >= 0% (0 means disabled)")
    @DecimalMax(value = "500.00", message = "Upper threshold cannot exceed 500%")
    private BigDecimal upperThresholdPercent;

    @DecimalMin(value = "-100.00", message = "Lower threshold cannot exceed 100%")
    @DecimalMax(value = "100.00", message = "Lower threshold cannot exceed 100%")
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
