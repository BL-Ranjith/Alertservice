package com.portfolio.alert.mapper;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.util.ThresholdHelper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Dedicated mapper component for converting between Entities and DTOs.
 */
@Component
public class ThresholdMapper {

    public AlertThreshold toEntity(CreateThresholdRequest request, BigDecimal upper, BigDecimal lower) {
        AlertThreshold entity = new AlertThreshold();
        entity.setUserId(ThresholdHelper.normalizeUserId(request.getUserId()));
        entity.setStockId(request.getStockId());
        entity.setTickerSymbol(ThresholdHelper.normalizeTickerSymbol(request.getTickerSymbol()));
        entity.setUpperThresholdPercent(upper);
        entity.setLowerThresholdPercent(lower);
        return entity;
    }

    public void updateEntity(AlertThreshold entity, BigDecimal upper, BigDecimal lower) {
        entity.setUpperThresholdPercent(upper);
        entity.setLowerThresholdPercent(lower);
    }

    public ThresholdResponse toResponse(AlertThreshold entity, String message) {
        boolean upperEnabled = entity.getUpperThresholdPercent() != null
                && entity.getUpperThresholdPercent().compareTo(BigDecimal.ZERO) > 0;
        boolean lowerEnabled = entity.getLowerThresholdPercent() != null
                && entity.getLowerThresholdPercent().compareTo(BigDecimal.ZERO) < 0;

        return new ThresholdResponse(
                message,
                entity.getId(),
                entity.getUserId(),
                entity.getStockId(),
                entity.getTickerSymbol(),
                entity.getUpperThresholdPercent(),
                entity.getLowerThresholdPercent(),
                upperEnabled,
                lowerEnabled,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
