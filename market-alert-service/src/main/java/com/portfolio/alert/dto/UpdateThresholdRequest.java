package com.portfolio.alert.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.portfolio.alert.entity.ThresholdStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

public class UpdateThresholdRequest {

    @DecimalMin(value = "0.01", message = "Upper threshold cannot be 0 or negative on update; must be between 0.01% and 500.00%")
    @DecimalMax(value = "500.00", message = "Upper threshold cannot exceed 500%")
    private BigDecimal upperThresholdPercent;

    @DecimalMin(value = "-100.00", message = "Lower threshold cannot exceed 100%")
    @DecimalMax(value = "100.00", message = "Lower threshold cannot exceed 100%")
    private BigDecimal lowerThresholdPercent;

    private ThresholdStatus status;

    public UpdateThresholdRequest() {
    }

    public UpdateThresholdRequest(BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent) {
        this(upperThresholdPercent, lowerThresholdPercent, null);
    }

    public UpdateThresholdRequest(BigDecimal upperThresholdPercent, BigDecimal lowerThresholdPercent, ThresholdStatus status) {
        this.upperThresholdPercent = upperThresholdPercent;
        this.lowerThresholdPercent = lowerThresholdPercent;
        this.status = status;
    }

    @JsonIgnore
    @AssertTrue(message = "Lower threshold cannot be 0 on update; provide a non-zero value (magnitude 0.01% to 100.00%)")
    public boolean isLowerThresholdNonZero() {
        return lowerThresholdPercent == null || lowerThresholdPercent.compareTo(BigDecimal.ZERO) != 0;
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

    public ThresholdStatus getStatus() {
        return status;
    }

    public void setStatus(ThresholdStatus status) {
        this.status = status;
    }
}
