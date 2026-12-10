package com.portfolio.alert.dto;

import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request payload for optional edit action on a triggered alert history row.
 */
public class UpdateAlertHistoryRequest {

    @Size(max = 20, message = "Status cannot exceed 20 characters")
    private String status;

    private BigDecimal thresholdPercent;

    public UpdateAlertHistoryRequest() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getThresholdPercent() {
        return thresholdPercent;
    }

    public void setThresholdPercent(BigDecimal thresholdPercent) {
        this.thresholdPercent = thresholdPercent;
    }
}
