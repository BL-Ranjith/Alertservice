package com.portfolio.alert.service;

import com.portfolio.alert.controller.AlertHistoryController;
import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.dto.UserAlertHistoryResponse;
import com.portfolio.alert.entity.AlertHistory;
import com.portfolio.alert.entity.AlertType;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertHistoryRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlertHistoryServiceAndControllerTest {

    @Mock
    private AlertHistoryRepository alertHistoryRepository;

    @Mock
    private HttpServletRequest httpRequest;

    private AlertHistoryServiceImpl alertHistoryService;
    private AlertHistoryController alertHistoryController;

    @BeforeEach
    void setUp() {
        alertHistoryService = new AlertHistoryServiceImpl(alertHistoryRepository);
        alertHistoryController = new AlertHistoryController(alertHistoryService);
        lenient().when(httpRequest.getRequestURI()).thenReturn("/api/v3/alerts/history");
        lenient().when(httpRequest.getMethod()).thenReturn("PUT");
    }

    @Test
    @DisplayName("Persists triggered alerts in alert_history with is_cleared=0 and fetches newest-first where is_cleared=0")
    void recordAndFetchTriggeredAlerts_PersistsAndQueriesIsClearedZero() {
        ThresholdAlertEvent liveReliance = buildEvent(
                "UPPER_CROSSED", new BigDecimal("20.00"), LocalDateTime.of(2026, 3, 23, 17, 26, 50));

        when(alertHistoryRepository.save(any(AlertHistory.class))).thenAnswer(inv -> {
            AlertHistory saved = inv.getArgument(0);
            saved.setId(101L);
            return saved;
        });

        AlertHistoryResponse recorded = alertHistoryService.recordTriggeredAlert(liveReliance);
        assertNotNull(recorded);
        assertEquals(101L, recorded.getId());
        assertFalse(recorded.getIsCleared());
        assertEquals("UPPER Threshold Breached! RELIANCE is up 20.00%", recorded.getMessage());

        ArgumentCaptor<AlertHistory> captor = ArgumentCaptor.forClass(AlertHistory.class);
        verify(alertHistoryRepository, times(1)).save(captor.capture());
        assertFalse(captor.getValue().isCleared());
        assertEquals(AlertType.UPPER, captor.getValue().getAlertType());

        AlertHistory row1 = new AlertHistory();
        row1.setId(101L);
        row1.setThresholdId(10L);
        row1.setUserId("vimalesh@gmail.com");
        row1.setStockId(1L);
        row1.setTickerSymbol("RELIANCE");
        row1.setAlertType(AlertType.UPPER);
        row1.setAlertTypeLabel("Upper threshold");
        row1.setThresholdPercent(new BigDecimal("10.00"));
        row1.setStatus("DISPATCHED");
        row1.setMessage("UPPER Threshold Breached! RELIANCE is up 20.00%");
        row1.setIsCleared(false);
        row1.setTriggeredAt(LocalDateTime.of(2026, 3, 23, 17, 26, 50));

        when(alertHistoryRepository.findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc("vimalesh@gmail.com"))
                .thenReturn(List.of(row1));

        UserAlertHistoryResponse res = alertHistoryController
                .getAlertHistoryByUser("vimalesh@gmail.com", httpRequest).getBody();

        assertNotNull(res);
        assertEquals(1, res.getCount());
        assertEquals("RELIANCE", res.getAlerts().get(0).getTickerSymbol());
        assertFalse(res.getAlerts().get(0).getIsCleared());
    }

    @Test
    @DisplayName("Clear/Update endpoints set is_cleared=1 for all, ticker, ticker+upper/lower, and id")
    void clearByTickerTypeIdAndAll_SetIsClearedToOne() {
        SseEmitter emitter = alertHistoryController.streamDispatchedAlerts("vimalesh@gmail.com", httpRequest);
        assertNotNull(emitter);

        // 1) Clear by ticker (ALL)
        when(alertHistoryRepository.markClearedByUserIdAndTicker("vimalesh@gmail.com", "BAJAJ-AUTO"))
                .thenReturn(1);
        Map<String, Object> clearedTicker = alertHistoryController
                .deleteAlertHistoryByTicker("vimalesh@gmail.com", "BAJAJ-AUTO", null, null, null, null, httpRequest)
                .getBody();
        assertNotNull(clearedTicker);
        assertEquals("BAJAJ-AUTO", clearedTicker.get("tickerSymbol"));
        assertEquals("ALL", clearedTicker.get("alertType"));
        assertEquals(1, clearedTicker.get("isCleared"));
        assertEquals(1, clearedTicker.get("dbUpdatedCount"));

        // 2) Clear by ticker + lowercase ?alert=upper
        when(alertHistoryRepository.markClearedByUserIdAndTickerAndAlertType("vimalesh@gmail.com", "RELIANCE", AlertType.UPPER))
                .thenReturn(1);
        Map<String, Object> clearedUpper = alertHistoryController
                .deleteAlertHistoryByTicker("vimalesh@gmail.com", "RELIANCE", null, null, "upper", null, httpRequest)
                .getBody();
        assertNotNull(clearedUpper);
        assertEquals("UPPER", clearedUpper.get("alertType"));
        assertEquals(1, clearedUpper.get("isCleared"));

        // 3) Clear by ticker + JSON body {"alert": "lower"}
        when(alertHistoryRepository.markClearedByUserIdAndTickerAndAlertType("vimalesh@gmail.com", "SBIN", AlertType.LOWER))
                .thenReturn(1);
        Map<String, Object> clearedLower = alertHistoryController
                .deleteAlertHistoryByTicker("vimalesh@gmail.com", "SBIN", null, null, null, Map.of("alert", "lower"), httpRequest)
                .getBody();
        assertNotNull(clearedLower);
        assertEquals("LOWER", clearedLower.get("alertType"));

        // 4) Clear single alert_history row by ID
        when(alertHistoryRepository.markClearedByIdAndUserId(55L, "vimalesh@gmail.com")).thenReturn(1);
        Map<String, Object> clearedById = alertHistoryController
                .clearAlertHistoryById("vimalesh@gmail.com", 55L, httpRequest)
                .getBody();
        assertNotNull(clearedById);
        assertEquals(55L, clearedById.get("id"));
        assertEquals(1, clearedById.get("isCleared"));

        // 5) Clear All for user
        when(alertHistoryRepository.markAllClearedByUserId("vimalesh@gmail.com")).thenReturn(3);
        Map<String, Object> clearedAll = alertHistoryController
                .clearAlertHistory("vimalesh@gmail.com", null, null, null, null, httpRequest).getBody();
        assertNotNull(clearedAll);
        assertEquals(1, clearedAll.get("isCleared"));
        assertEquals(3, clearedAll.get("dbUpdatedCount"));

        // 6) Invalid alertType & missing rows
        assertThrows(InvalidThresholdException.class, () -> alertHistoryController
                .deleteAlertHistoryByTicker("vimalesh@gmail.com", "SBIN", "invalid", null, null, null, httpRequest));

        when(alertHistoryRepository.markClearedByUserIdAndTicker("vimalesh@gmail.com", "UNKNOWN"))
                .thenReturn(0);
        assertThrows(ResourceNotFoundException.class,
                () -> alertHistoryController.clearAlertHistory("vimalesh@gmail.com", "UNKNOWN", null, null, null, httpRequest));
    }

    @Test
    @DisplayName("Upserts by eventId: TRIGGERED on breach -> DISPATCHED on mail send -> EMAIL_FAILED on mail failure without duplicate rows")
    void recordAndUpdateStatusByEventId_NoDuplicates() {
        ThresholdAlertEvent event = buildEvent(
                "LOWER_CROSSED", new BigDecimal("-6.00"), LocalDateTime.of(2026, 12, 14, 12, 20, 0));

        AlertHistory savedInitial = new AlertHistory();
        savedInitial.setId(200L);
        savedInitial.setEventId(event.getEventId());
        savedInitial.setUserId("vimalesh@gmail.com");
        savedInitial.setTickerSymbol("RELIANCE");
        savedInitial.setAlertType(AlertType.LOWER);
        savedInitial.setStatus("TRIGGERED");
        savedInitial.setMessage("LOWER Threshold Breached! RELIANCE is down 6.00%");
        savedInitial.setIsCleared(false);
        savedInitial.setTriggeredAt(event.getTriggeredAt());

        when(alertHistoryRepository.findFirstByEventId(event.getEventId()))
                .thenReturn(java.util.Optional.empty())
                .thenReturn(java.util.Optional.of(savedInitial))
                .thenReturn(java.util.Optional.of(savedInitial));
        when(alertHistoryRepository.save(any(AlertHistory.class))).thenAnswer(inv -> {
            AlertHistory row = inv.getArgument(0);
            if (row.getId() == null) {
                row.setId(200L);
            }
            return row;
        });

        AlertHistoryResponse triggered = alertHistoryService.recordTriggeredAlert(event, "TRIGGERED");
        assertNotNull(triggered);
        assertEquals("TRIGGERED", triggered.getStatus());

        AlertHistoryResponse dispatched = alertHistoryService.recordTriggeredAlert(event);
        assertNotNull(dispatched);
        assertEquals(200L, dispatched.getId());
        assertEquals("DISPATCHED", dispatched.getStatus());

        alertHistoryService.markEmailFailed(event);
        assertEquals("EMAIL_FAILED", savedInitial.getStatus());
    }

    @Test
    @DisplayName("Ignores null event or blank userId safely")
    void invalidInputs_ReturnNull() {
        assertNull(alertHistoryService.recordTriggeredAlert(null));
        ThresholdAlertEvent blankUser = buildEvent("UPPER_CROSSED", new BigDecimal("10.00"), LocalDateTime.now());
        blankUser.setUserId("  ");
        assertNull(alertHistoryService.recordTriggeredAlert(blankUser));
    }

    @Test
    @DisplayName("Falls back to in-memory alert history if DB persistence fails so alerts still show")
    void dbSaveFailure_FallsBackToInMemoryAndAppearsInGet() {
        ThresholdAlertEvent event = buildEvent(
                "UPPER_CROSSED", new BigDecimal("15.00"), LocalDateTime.of(2026, 12, 14, 15, 0, 0));

        when(alertHistoryRepository.findFirstByEventId(event.getEventId())).thenReturn(java.util.Optional.empty());
        when(alertHistoryRepository.save(any(AlertHistory.class))).thenThrow(new RuntimeException("Legacy column error"));
        when(alertHistoryRepository.findByUserIdAndIsClearedFalseOrderByTriggeredAtDesc("vimalesh@gmail.com"))
                .thenReturn(List.of());

        AlertHistoryResponse recorded = alertHistoryService.recordTriggeredAlert(event, "TRIGGERED");
        assertNotNull(recorded);
        assertEquals("RELIANCE", recorded.getTickerSymbol());

        UserAlertHistoryResponse history = alertHistoryService.getAlertHistoryByUser("vimalesh@gmail.com");
        assertEquals(1, history.getCount());
        assertEquals("UPPER Threshold Breached! RELIANCE is up 15.00%", history.getAlerts().get(0).getMessage());
    }

    private ThresholdAlertEvent buildEvent(String breachType, BigDecimal changePct, LocalDateTime triggeredAt) {
        ThresholdAlertEvent event = new ThresholdAlertEvent();
        event.setEventId("evt-" + breachType);
        event.setThresholdId(10L);
        event.setUserId("vimalesh@gmail.com");
        event.setRecipientEmail("vimalesh@gmail.com");
        event.setStockId(1L);
        event.setTickerSymbol("RELIANCE");
        event.setQuantity(10);
        event.setBuyPrice(new BigDecimal("100.00"));
        event.setCurrentPrice(new BigDecimal("110.00"));
        event.setCurrentValuation(new BigDecimal("1100.00"));
        event.setGainOrLossAmount(new BigDecimal("100.00"));
        event.setGainOrLossPercent(changePct);
        event.setBreachType(breachType);
        event.setThresholdLimitPercent(changePct);
        event.setTriggeredAt(triggeredAt);
        return event;
    }
}
