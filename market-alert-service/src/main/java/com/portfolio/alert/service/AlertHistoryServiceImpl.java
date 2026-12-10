package com.portfolio.alert.service;

import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.dto.UpdateAlertHistoryRequest;
import com.portfolio.alert.dto.UserAlertHistoryResponse;
import com.portfolio.alert.entity.AlertHistory;
import com.portfolio.alert.entity.AlertType;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertHistoryRepository;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service managing triggered alert history rows (up to 2 rows per user+stock: UPPER & LOWER)
 * recorded once a real alert email has been dispatched.
 */
@Service
@Transactional
public class AlertHistoryServiceImpl implements AlertHistoryService {

    private static final Logger logger = LoggerFactory.getLogger(AlertHistoryServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final String DEFAULT_STATUS = "TRIGGERED";

    private final AlertHistoryRepository alertHistoryRepository;

    public AlertHistoryServiceImpl(AlertHistoryRepository alertHistoryRepository) {
        this.alertHistoryRepository = alertHistoryRepository;
    }

    @Override
    public AlertHistoryResponse recordTriggeredAlert(ThresholdAlertEvent event) {
        if (event == null || event.getUserId() == null || event.getStockId() == null) {
            logger.warn("Skipping alert history record - missing event/userId/stockId");
            return null;
        }

        String normalizedUser = ThresholdHelper.normalizeUserId(event.getUserId());
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(event.getTickerSymbol());
        AlertType alertType = resolveAlertType(event.getBreachType());

        AlertHistory history = alertHistoryRepository
                .findByUserIdAndStockIdAndAlertType(normalizedUser, event.getStockId(), alertType)
                .orElseGet(AlertHistory::new);

        history.setThresholdId(event.getThresholdId());
        history.setUserId(normalizedUser);
        history.setStockId(event.getStockId());
        history.setTickerSymbol(normalizedTicker);
        history.setAlertType(alertType);
        history.setThresholdPercent(event.getThresholdLimitPercent() != null
                ? event.getThresholdLimitPercent().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        history.setStatus(DEFAULT_STATUS);
        history.setTriggeredPrice(event.getCurrentPrice());
        history.setBuyPrice(event.getBuyPrice());
        history.setQuantity(event.getQuantity());
        history.setCurrentValuation(event.getCurrentValuation());
        history.setGainOrLossAmount(event.getGainOrLossAmount());
        history.setGainOrLossPercent(event.getGainOrLossPercent());
        history.setTriggeredAt(event.getTriggeredAt() != null ? event.getTriggeredAt() : LocalDateTime.now());

        AlertHistory saved = alertHistoryRepository.save(history);

        auditLogger.info("ACTION=ALERT_HISTORY_RECORDED | STATUS=SUCCESS | historyId={} | thresholdId={} | userId='{}' | stockId={} | ticker='{}' | alertType={} | threshold={}%",
                saved.getId(), saved.getThresholdId(), saved.getUserId(), saved.getStockId(),
                saved.getTickerSymbol(), saved.getAlertType(), saved.getThresholdPercent());

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public UserAlertHistoryResponse getAlertHistoryByUser(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        List<AlertHistoryResponse> rows = alertHistoryRepository
                .findByUserIdOrderByTriggeredAtDesc(normalizedUser)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        String message = rows.isEmpty()
                ? String.format("No triggered alerts found for user '%s'.", normalizedUser)
                : String.format("Retrieved %d triggered alert(s) for user '%s'.", rows.size(), normalizedUser);

        return new UserAlertHistoryResponse(message, normalizedUser, rows.size(), rows);
    }

    @Override
    @Transactional(readOnly = true)
    public UserAlertHistoryResponse getAlertHistoryByUserAndStock(String userId, Long stockId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        List<AlertHistoryResponse> rows = alertHistoryRepository
                .findByUserIdAndStockIdOrderByAlertTypeAsc(normalizedUser, stockId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        String message = rows.isEmpty()
                ? String.format("No triggered alerts found for user '%s' and stockId=%d.", normalizedUser, stockId)
                : String.format("Retrieved %d triggered alert(s) for user '%s' and stockId=%d.",
                        rows.size(), normalizedUser, stockId);

        return new UserAlertHistoryResponse(message, normalizedUser, rows.size(), rows);
    }

    @Override
    public AlertHistoryResponse updateAlertHistory(Long id, UpdateAlertHistoryRequest request) {
        if (request == null || ((request.getStatus() == null || request.getStatus().isBlank())
                && request.getThresholdPercent() == null)) {
            throw new InvalidThresholdException("At least one of status or thresholdPercent must be provided.");
        }

        AlertHistory existing = alertHistoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No alert history record found with id '" + id + "'"));

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            existing.setStatus(request.getStatus().trim().toUpperCase());
        }
        if (request.getThresholdPercent() != null) {
            existing.setThresholdPercent(request.getThresholdPercent().setScale(2, RoundingMode.HALF_UP));
        }

        AlertHistory updated = alertHistoryRepository.save(existing);

        auditLogger.info("ACTION=UPDATE_ALERT_HISTORY | STATUS=SUCCESS | historyId={} | userId='{}' | ticker='{}' | newStatus={} | newThreshold={}%",
                updated.getId(), updated.getUserId(), updated.getTickerSymbol(),
                updated.getStatus(), updated.getThresholdPercent());

        return toResponse(updated);
    }

    @Override
    public Map<String, Object> deleteAlertHistory(Long id) {
        AlertHistory existing = alertHistoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No alert history record found with id '" + id + "'"));

        alertHistoryRepository.delete(existing);

        auditLogger.info("ACTION=DELETE_ALERT_HISTORY | STATUS=SUCCESS | historyId={} | userId='{}' | ticker='{}' | alertType={}",
                id, existing.getUserId(), existing.getTickerSymbol(), existing.getAlertType());

        return Map.of(
                "message", "Triggered alert record deleted successfully.",
                "deletedId", id,
                "userId", existing.getUserId(),
                "stockId", existing.getStockId(),
                "tickerSymbol", existing.getTickerSymbol(),
                "alertType", existing.getAlertType(),
                "timestamp", LocalDateTime.now()
        );
    }

    private AlertType resolveAlertType(String breachType) {
        if (breachType != null && breachType.toUpperCase().contains("LOWER")) {
            return AlertType.LOWER;
        }
        return AlertType.UPPER;
    }

    private AlertHistoryResponse toResponse(AlertHistory entity) {
        AlertHistoryResponse dto = new AlertHistoryResponse();
        dto.setId(entity.getId());
        dto.setThresholdId(entity.getThresholdId());
        dto.setUserId(entity.getUserId());
        dto.setStockId(entity.getStockId());
        dto.setTickerSymbol(entity.getTickerSymbol());
        dto.setAlertType(entity.getAlertType());
        dto.setAlertTypeLabel(entity.getAlertType() != null ? entity.getAlertType().getLabel() : null);
        dto.setThresholdPercent(entity.getThresholdPercent());
        dto.setStatus(entity.getStatus());
        dto.setTriggeredPrice(entity.getTriggeredPrice());
        dto.setBuyPrice(entity.getBuyPrice());
        dto.setQuantity(entity.getQuantity());
        dto.setCurrentValuation(entity.getCurrentValuation());
        dto.setGainOrLossAmount(entity.getGainOrLossAmount());
        dto.setGainOrLossPercent(entity.getGainOrLossPercent());
        dto.setTriggeredAt(entity.getTriggeredAt());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());
        return dto;
    }
}
