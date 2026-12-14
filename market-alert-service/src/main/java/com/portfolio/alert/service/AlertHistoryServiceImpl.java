package com.portfolio.alert.service;

import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.dto.UserAlertHistoryResponse;
import com.portfolio.alert.entity.AlertHistory;
import com.portfolio.alert.entity.AlertType;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertHistoryRepository;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Dispatched Alerts History service persisted in `alert_history`
 * (`is_cleared`: 0/false = show in Alert History, 1/true = cleared).
 */
@Service
public class AlertHistoryServiceImpl implements AlertHistoryService {

    private static final Logger logger = LoggerFactory.getLogger(AlertHistoryServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final int MAX_HISTORY_PER_USER = 1000;
    private static final long SSE_TIMEOUT_MS = 30L * 60L * 1000L;
    private static final DateTimeFormatter DISPLAY_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    private final AlertHistoryRepository alertHistoryRepository;
    private final AtomicLong idSequence = new AtomicLong(1L);
    private final Map<String, Deque<AlertHistoryResponse>> historyByUser = new ConcurrentHashMap<>();
    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

    public AlertHistoryServiceImpl() {
        this(null);
    }

    @Autowired
    public AlertHistoryServiceImpl(AlertHistoryRepository alertHistoryRepository) {
        this.alertHistoryRepository = alertHistoryRepository;
    }

    @Override
    @Transactional
    public AlertHistoryResponse recordTriggeredAlert(ThresholdAlertEvent event) {
        return recordTriggeredAlert(event, "DISPATCHED");
    }

    @Override
    @Transactional
    public AlertHistoryResponse recordTriggeredAlert(ThresholdAlertEvent event, String status) {
        if (event == null || event.getUserId() == null || event.getUserId().isBlank()) {
            logger.warn("Skipping dispatched alert history - missing event or userId");
            return null;
        }

        String normalizedUser = ThresholdHelper.normalizeUserId(event.getUserId());
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(event.getTickerSymbol());
        AlertType alertType = resolveAlertType(event.getBreachType());
        LocalDateTime triggeredAt = event.getTriggeredAt() != null ? event.getTriggeredAt() : LocalDateTime.now();
        String targetStatus = (status != null && !status.isBlank()) ? status : "DISPATCHED";

        BigDecimal movePercent = resolveMovePercent(event);
        BigDecimal thresholdPct = event.getThresholdLimitPercent() != null
                ? event.getThresholdLimitPercent().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String formattedMessage = buildAlertMessage(alertType, normalizedTicker, movePercent);
        if (formattedMessage.length() > 500) {
            formattedMessage = formattedMessage.substring(0, 500);
        }

        boolean isNewRow = true;
        AlertHistory entity = new AlertHistory();
        if (alertHistoryRepository != null
                && event.getEventId() != null && !event.getEventId().isBlank()) {
            AlertHistory existingRow = alertHistoryRepository.findFirstByEventId(event.getEventId()).orElse(null);
            if (existingRow != null) {
                entity = existingRow;
                isNewRow = false;
            }
        }

        if (isNewRow) {
            entity.setEventId(event.getEventId());
            entity.setThresholdId(event.getThresholdId());
            entity.setUserId(normalizedUser);
            entity.setStockId(event.getStockId());
            entity.setTickerSymbol(normalizedTicker);
            entity.setAlertType(alertType);
            entity.setAlertTypeLabel(alertType.getLabel());
            entity.setThresholdPercent(thresholdPct);
            entity.setMessage(formattedMessage);
            entity.setTriggeredPrice(event.getCurrentPrice());
            entity.setBuyPrice(event.getBuyPrice());
            entity.setQuantity(event.getQuantity());
            entity.setCurrentValuation(event.getCurrentValuation());
            entity.setGainOrLossAmount(event.getGainOrLossAmount());
            entity.setGainOrLossPercent(movePercent);
            entity.setIsCleared(false);
            entity.setTriggeredAt(triggeredAt);
        }
        entity.setStatus(targetStatus);

        AlertHistoryResponse item;
        if (alertHistoryRepository != null) {
            try {
                AlertHistory saved = alertHistoryRepository.save(entity);
                AlertHistory effective = saved != null ? saved : entity;
                if (effective.getId() == null) {
                    effective.setId(idSequence.getAndIncrement());
                }
                item = toResponse(effective);
            } catch (Exception dbEx) {
                logger.error("Failed persisting alert_history row for eventId='{}', falling back to in-memory history: {}",
                        event.getEventId(), dbEx.getMessage(), dbEx);
                if (entity.getId() == null) {
                    entity.setId(idSequence.getAndIncrement());
                }
                item = toResponse(entity);
                storeInMemoryHistory(normalizedUser, event.getEventId(), item);
            }
        } else {
            entity.setId(idSequence.getAndIncrement());
            item = toResponse(entity);
            storeInMemoryHistory(normalizedUser, event.getEventId(), item);
        }

        auditLogger.info("ACTION=DISPATCHED_ALERT_RECORDED | STATUS={} | id={} | userId='{}' | alertType={} | message='{}'",
                targetStatus, item.getId(), normalizedUser, alertType, formattedMessage);

        if (isNewRow || "DISPATCHED".equalsIgnoreCase(targetStatus)) {
            broadcastToSubscribers(normalizedUser, item);
        }
        return item;
    }

    private void storeInMemoryHistory(String normalizedUser, String eventId, AlertHistoryResponse item) {
        Deque<AlertHistoryResponse> deque = historyByUser.computeIfAbsent(
                normalizedUser, k -> new ConcurrentLinkedDeque<>());
        if (eventId != null && !eventId.isBlank()) {
            deque.removeIf(existing -> existing.getId() != null && existing.getId().equals(item.getId()));
        }
        deque.addFirst(item);
        while (deque.size() > MAX_HISTORY_PER_USER) {
            deque.pollLast();
        }
    }

    @Override
    @Transactional
    public void markEmailFailed(ThresholdAlertEvent event) {
        if (alertHistoryRepository == null || event == null
                || event.getEventId() == null || event.getEventId().isBlank()) {
            return;
        }
        alertHistoryRepository.findFirstByEventId(event.getEventId()).ifPresent(row -> {
            row.setStatus("EMAIL_FAILED");
            alertHistoryRepository.save(row);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public UserAlertHistoryResponse getAlertHistoryByUser(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        List<AlertHistoryResponse> items = new ArrayList<>();

        if (alertHistoryRepository != null) {
            List<AlertHistory> rows = alertHistoryRepository
                    .findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc(normalizedUser);
            for (AlertHistory row : rows) {
                items.add(toResponse(row));
            }
            Deque<AlertHistoryResponse> fallback = historyByUser.get(normalizedUser);
            if (fallback != null && !fallback.isEmpty()) {
                for (AlertHistoryResponse memItem : fallback) {
                    boolean alreadyPresent = items.stream()
                            .anyMatch(dbItem -> dbItem.getId() != null && dbItem.getId().equals(memItem.getId()));
                    if (!alreadyPresent) {
                        items.add(memItem);
                    }
                }
            }
        } else {
            Deque<AlertHistoryResponse> deque = historyByUser.get(normalizedUser);
            if (deque != null) {
                items.addAll(deque);
            }
        }

        String message = items.isEmpty()
                ? String.format("No dispatched alerts yet for user '%s'.", normalizedUser)
                : String.format("Retrieved %d dispatched alert(s) for user '%s'.", items.size(), normalizedUser);

        return new UserAlertHistoryResponse(message, normalizedUser, items.size(), items);
    }

    @Override
    public SseEmitter subscribe(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        CopyOnWriteArrayList<SseEmitter> list = emittersByUser.computeIfAbsent(
                normalizedUser, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        Runnable cleanup = () -> list.remove(emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("Subscribed to dispatched alerts for " + normalizedUser));
            emitter.send(SseEmitter.event()
                    .name("initial-alerts")
                    .data(getAlertHistoryByUser(normalizedUser)));
        } catch (IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    @Override
    @Transactional
    public Map<String, Object> clearAlertHistory(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        Deque<AlertHistoryResponse> removed = historyByUser.remove(normalizedUser);
        int memoryCleared = removed != null ? removed.size() : 0;

        int dbUpdated = alertHistoryRepository != null
                ? alertHistoryRepository.markAllClearedByUserId(normalizedUser)
                : 0;

        auditLogger.info("ACTION=CLEAR_ALL_ALERT_HISTORY | STATUS=SUCCESS | userId='{}' | memoryCleared={} | dbUpdated={}",
                normalizedUser, memoryCleared, dbUpdated);

        return Map.of(
                "message", "Cleared all dispatched alert history for user '" + normalizedUser + "'.",
                "userId", normalizedUser,
                "clearedCount", memoryCleared,
                "dbUpdatedCount", dbUpdated,
                "isCleared", 1,
                "timestamp", LocalDateTime.now()
        );
    }

    @Override
    @Transactional
    public Map<String, Object> deleteAlertHistoryByTicker(String userId, String tickerSymbol, AlertType alertType) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(tickerSymbol);

        int memoryRemoved = 0;
        Deque<AlertHistoryResponse> deque = historyByUser.get(normalizedUser);
        if (deque != null) {
            Iterator<AlertHistoryResponse> it = deque.iterator();
            while (it.hasNext()) {
                AlertHistoryResponse item = it.next();
                boolean tickerMatches = normalizedTicker.equalsIgnoreCase(item.getTickerSymbol());
                boolean typeMatches = alertType == null || alertType == item.getAlertType();
                if (tickerMatches && typeMatches) {
                    it.remove();
                    memoryRemoved++;
                }
            }
        }

        int dbUpdated = 0;
        if (alertHistoryRepository != null) {
            if (alertType != null) {
                dbUpdated = alertHistoryRepository.markClearedByUserIdAndTickerAndAlertType(
                        normalizedUser, normalizedTicker, alertType);
            } else {
                dbUpdated = alertHistoryRepository.markClearedByUserIdAndTicker(
                        normalizedUser, normalizedTicker);
            }
        }

        if (memoryRemoved == 0 && dbUpdated == 0) {
            String typeDesc = alertType != null ? alertType.name() + " " : "";
            throw new ResourceNotFoundException(
                    "No active " + typeDesc + "alert history found for user '" + normalizedUser + "' and ticker '" + normalizedTicker + "'");
        }

        auditLogger.info("ACTION=CLEAR_ALERT_HISTORY_BY_TICKER | STATUS=SUCCESS | userId='{}' | ticker='{}' | alertType={} | memoryRemoved={} | dbUpdated={}",
                normalizedUser, normalizedTicker, alertType, memoryRemoved, dbUpdated);

        return Map.of(
                "message", "Updated alert history (is_cleared=1) for ticker '" + normalizedTicker + "' successfully.",
                "userId", normalizedUser,
                "tickerSymbol", normalizedTicker,
                "alertType", alertType != null ? alertType.name() : "ALL",
                "memoryRemovedCount", memoryRemoved,
                "dbUpdatedCount", dbUpdated,
                "isCleared", 1,
                "timestamp", LocalDateTime.now()
        );
    }

    @Override
    @Transactional
    public Map<String, Object> clearAlertHistoryById(String userId, Long historyId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        int dbUpdated = alertHistoryRepository != null
                ? alertHistoryRepository.markClearedByIdAndUserId(historyId, normalizedUser)
                : 0;

        if (dbUpdated == 0) {
            throw new ResourceNotFoundException(
                    "No active alert history found for user '" + normalizedUser + "' and id=" + historyId);
        }

        auditLogger.info("ACTION=CLEAR_ALERT_HISTORY_BY_ID | STATUS=SUCCESS | userId='{}' | historyId={} | dbUpdated={}",
                normalizedUser, historyId, dbUpdated);

        return Map.of(
                "message", "Updated alert history (is_cleared=1) for id=" + historyId + " successfully.",
                "userId", normalizedUser,
                "id", historyId,
                "dbUpdatedCount", dbUpdated,
                "isCleared", 1,
                "timestamp", LocalDateTime.now()
        );
    }

    private AlertHistoryResponse toResponse(AlertHistory entity) {
        AlertHistoryResponse item = new AlertHistoryResponse();
        item.setId(entity.getId());
        item.setThresholdId(entity.getThresholdId());
        item.setUserId(entity.getUserId());
        item.setStockId(entity.getStockId());
        item.setTickerSymbol(entity.getTickerSymbol());
        item.setAlertType(entity.getAlertType());
        item.setAlertTypeLabel(entity.getAlertTypeLabel() != null
                ? entity.getAlertTypeLabel()
                : (entity.getAlertType() != null ? entity.getAlertType().getLabel() : null));
        item.setThresholdPercent(entity.getThresholdPercent());
        item.setStatus(entity.getStatus());
        item.setMessage(entity.getMessage());
        item.setTriggeredPrice(entity.getTriggeredPrice());
        item.setBuyPrice(entity.getBuyPrice());
        item.setQuantity(entity.getQuantity());
        item.setCurrentValuation(entity.getCurrentValuation());
        item.setGainOrLossAmount(entity.getGainOrLossAmount());
        item.setGainOrLossPercent(entity.getGainOrLossPercent());
        item.setTriggeredAt(entity.getTriggeredAt());
        item.setDisplayTimestamp(entity.getTriggeredAt() != null
                ? entity.getTriggeredAt().format(DISPLAY_TIME_FORMAT)
                : null);
        item.setIsCleared(entity.isCleared());
        return item;
    }

    private void broadcastToSubscribers(String userId, AlertHistoryResponse item) {
        CopyOnWriteArrayList<SseEmitter> subscribers = emittersByUser.get(userId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event()
                        .name("dispatched-alert")
                        .data(item));
            } catch (Exception ex) {
                subscribers.remove(emitter);
            }
        }
    }

    @Scheduled(fixedRate = 25000)
    public void sendSseHeartbeats() {
        if (emittersByUser.isEmpty()) {
            return;
        }
        for (CopyOnWriteArrayList<SseEmitter> subscribers : emittersByUser.values()) {
            for (SseEmitter emitter : subscribers) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("heartbeat")
                            .data("ping"));
                } catch (Exception ex) {
                    subscribers.remove(emitter);
                }
            }
        }
    }

    private String buildAlertMessage(AlertType alertType, String ticker, BigDecimal absPercent) {
        String directionWord = alertType == AlertType.LOWER ? "down" : "up";
        return String.format("%s Threshold Breached! %s is %s %s%%",
                alertType.name(), ticker, directionWord, absPercent);
    }

    private BigDecimal resolveMovePercent(ThresholdAlertEvent event) {
        BigDecimal raw = event.getGainOrLossPercent() != null
                ? event.getGainOrLossPercent()
                : event.getThresholdLimitPercent();
        if (raw == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return raw.abs().setScale(2, RoundingMode.HALF_UP);
    }

    private AlertType resolveAlertType(String breachType) {
        if (breachType != null && breachType.toUpperCase().contains("LOWER")) {
            return AlertType.LOWER;
        }
        return AlertType.UPPER;
    }
}
