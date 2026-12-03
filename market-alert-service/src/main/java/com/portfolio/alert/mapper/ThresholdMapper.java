package com.portfolio.alert.mapper;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.dto.UpdateThresholdRequest;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.util.ThresholdHelper;
import org.springframework.stereotype.Component;

/**
 * Dedicated mapper component for converting between Entities and DTOs.
 */
@Component
public class ThresholdMapper {

    public AlertThreshold toEntity(CreateThresholdRequest request) {
        AlertThreshold entity = new AlertThreshold();
        entity.setUserId(ThresholdHelper.normalizeUserId(request.getUserId()));
        entity.setStockSymbol(ThresholdHelper.normalizeStockSymbol(request.getStockSymbol()));
        entity.setUpperThresholdPercent(request.getUpperThresholdPercent());
        entity.setLowerThresholdPercent(request.getLowerThresholdPercent());
        return entity;
    }

    public void updateEntity(AlertThreshold entity, UpdateThresholdRequest request) {
        entity.setUpperThresholdPercent(request.getUpperThresholdPercent());
        entity.setLowerThresholdPercent(request.getLowerThresholdPercent());
    }

    public ThresholdResponse toResponse(AlertThreshold entity) {
        return new ThresholdResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getStockSymbol(),
                entity.getUpperThresholdPercent(),
                entity.getLowerThresholdPercent(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
