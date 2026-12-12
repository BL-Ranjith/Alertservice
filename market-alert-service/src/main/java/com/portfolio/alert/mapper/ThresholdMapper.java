package com.portfolio.alert.mapper;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.util.ThresholdHelper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Dedicated mapper component for converting between Entities and DTOs.
 */
@Component
public class ThresholdMapper {

    public AlertThreshold toEntity(CreateThresholdRequest request, Long stockId, String normalizedTicker,
                                   BigDecimal upper, BigDecimal lower) {
        AlertThreshold entity = new AlertThreshold();
        entity.setUserId(ThresholdHelper.normalizeUserId(request.getUserId()));
        entity.setStockId(stockId);
        entity.setTickerSymbol(normalizedTicker);
        entity.setUpperThresholdPercent(upper);
        entity.setLowerThresholdPercent(lower);
        entity.setUpperAlertSent(false);
        entity.setLowerAlertSent(false);
        entity.setStatus(ThresholdStatus.ACTIVE);
        return entity;
    }

    public void updateEntity(AlertThreshold entity, BigDecimal upper, BigDecimal lower) {
        entity.setUpperThresholdPercent(upper);
        entity.setLowerThresholdPercent(lower);
    }

    public void updateStatus(AlertThreshold entity, ThresholdStatus status) {
        if (status != null) {
            entity.setStatus(status);
        }
    }

    public ThresholdResponse toResponse(AlertThreshold entity, String message) {
        ThresholdStatus effectiveStatus = entity.getStatus() != null
                ? entity.getStatus()
                : ThresholdStatus.ACTIVE;
        boolean isActive = effectiveStatus == ThresholdStatus.ACTIVE;

        boolean upperEnabled = isActive
                && entity.getUpperThresholdPercent() != null
                && entity.getUpperThresholdPercent().compareTo(BigDecimal.ZERO) > 0;
        boolean lowerEnabled = isActive
                && entity.getLowerThresholdPercent() != null
                && entity.getLowerThresholdPercent().compareTo(BigDecimal.ZERO) < 0;

        return new ThresholdResponse(
                message,
                entity.getId(),
                entity.getUserId(),
                entity.getStockId(),
                entity.getTickerSymbol(),
                entity.getUpperThresholdPercent(),
                entity.getLowerThresholdPercent(),
                effectiveStatus,
                upperEnabled,
                lowerEnabled,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
