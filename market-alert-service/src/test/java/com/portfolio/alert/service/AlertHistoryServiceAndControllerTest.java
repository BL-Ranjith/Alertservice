package com.portfolio.alert.service;

import com.portfolio.alert.controller.AlertHistoryController;
import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.dto.UpdateAlertHistoryRequest;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
        lenient().when(httpRequest.getRequestURI()).thenReturn("/api/v1/alerts/history");
    }

    @Test
    @DisplayName("Records separate UPPER and LOWER rows per user+stock with status=TRIGGERED")
    void recordTriggeredAlert_CreatesUpperAndLowerRows() {
        ThresholdAlertEvent upperEvent = buildEvent(10L, "UPPER_CROSSED", new BigDecimal("10.00"));
        ThresholdAlertEvent lowerEvent = buildEvent(10L, "LOWER_CROSSED", new BigDecimal("-10.00"));

        when(alertHistoryRepository.findByUserIdAndStockIdAndAlertType("vimalesh@gmail.com", 8L, AlertType.UPPER))
                .thenReturn(Optional.empty());
        when(alertHistoryRepository.findByUserIdAndStockIdAndAlertType("vimalesh@gmail.com", 8L, AlertType.LOWER))
                .thenReturn(Optional.empty());
        when(alertHistoryRepository.save(any(AlertHistory.class))).thenAnswer(inv -> {
            AlertHistory h = inv.getArgument(0);
            h.setId(h.getAlertType() == AlertType.UPPER ? 1L : 2L);
            return h;
        });

        AlertHistoryResponse upperSaved = alertHistoryService.recordTriggeredAlert(upperEvent);
        AlertHistoryResponse lowerSaved = alertHistoryService.recordTriggeredAlert(lowerEvent);

        assertEquals(AlertType.UPPER, upperSaved.getAlertType());
        assertEquals("Upper threshold", upperSaved.getAlertTypeLabel());
        assertEquals(new BigDecimal("10.00"), upperSaved.getThresholdPercent());
        assertEquals("TRIGGERED", upperSaved.getStatus());
        assertEquals(10L, upperSaved.getThresholdId());

        assertEquals(AlertType.LOWER, lowerSaved.getAlertType());
        assertEquals("Lower threshold", lowerSaved.getAlertTypeLabel());
        assertEquals(new BigDecimal("-10.00"), lowerSaved.getThresholdPercent());
        assertEquals("TRIGGERED", lowerSaved.getStatus());
    }

    @Test
    @DisplayName("Controller GET, PUT, DELETE alert history endpoints work cleanly")
    void controllerEndpoints_GetUpdateDelete() {
        AlertHistory upper = new AlertHistory();
        upper.setId(1L);
        upper.setThresholdId(10L);
        upper.setUserId("vimalesh@gmail.com");
        upper.setStockId(8L);
        upper.setTickerSymbol("SBIN");
        upper.setAlertType(AlertType.UPPER);
        upper.setThresholdPercent(new BigDecimal("10.00"));
        upper.setStatus("TRIGGERED");
        upper.setTriggeredAt(LocalDateTime.now());

        when(alertHistoryRepository.findByUserIdOrderByTriggeredAtDesc("vimalesh@gmail.com"))
                .thenReturn(List.of(upper));
        when(alertHistoryRepository.findByUserIdAndStockIdOrderByAlertTypeAsc("vimalesh@gmail.com", 8L))
                .thenReturn(List.of(upper));
        when(alertHistoryRepository.findById(1L)).thenReturn(Optional.of(upper));
        when(alertHistoryRepository.save(any(AlertHistory.class))).thenAnswer(inv -> inv.getArgument(0));

        UserAlertHistoryResponse userRes = alertHistoryController
                .getAlertHistoryByUser("vimalesh@gmail.com", httpRequest).getBody();
        assertNotNull(userRes);
        assertEquals(1, userRes.getCount());
        assertEquals("SBIN", userRes.getAlerts().get(0).getTickerSymbol());

        UserAlertHistoryResponse stockRes = alertHistoryController
                .getAlertHistoryByUserAndStock("vimalesh@gmail.com", 8L, httpRequest).getBody();
        assertNotNull(stockRes);
        assertEquals(1, stockRes.getCount());

        UpdateAlertHistoryRequest updateReq = new UpdateAlertHistoryRequest();
        updateReq.setStatus("ACKNOWLEDGED");
        updateReq.setThresholdPercent(new BigDecimal("20.00"));
        AlertHistoryResponse updated = alertHistoryController.updateAlertHistory(1L, updateReq, httpRequest).getBody();
        assertNotNull(updated);
        assertEquals("ACKNOWLEDGED", updated.getStatus());
        assertEquals(new BigDecimal("20.00"), updated.getThresholdPercent());

        Map<String, Object> deleted = alertHistoryController.deleteAlertHistory(1L, httpRequest).getBody();
        assertNotNull(deleted);
        assertEquals(1L, deleted.get("deletedId"));
        verify(alertHistoryRepository, times(1)).delete(upper);
    }

    @Test
    @DisplayName("Validates missing records and empty update requests")
    void errorCases_ThrowExpectedExceptions() {
        assertNull(alertHistoryService.recordTriggeredAlert(null));

        when(alertHistoryRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> alertHistoryService.deleteAlertHistory(99L));
        assertThrows(InvalidThresholdException.class,
                () -> alertHistoryService.updateAlertHistory(99L, new UpdateAlertHistoryRequest()));
    }

    private ThresholdAlertEvent buildEvent(Long thresholdId, String breachType, BigDecimal limit) {
        ThresholdAlertEvent event = new ThresholdAlertEvent();
        event.setEventId("evt-" + breachType);
        event.setThresholdId(thresholdId);
        event.setUserId("vimalesh@gmail.com");
        event.setRecipientEmail("vimalesh@gmail.com");
        event.setStockId(8L);
        event.setTickerSymbol("SBIN");
        event.setQuantity(10);
        event.setBuyPrice(new BigDecimal("100.00"));
        event.setCurrentPrice(new BigDecimal("110.00"));
        event.setCurrentValuation(new BigDecimal("1100.00"));
        event.setGainOrLossAmount(new BigDecimal("100.00"));
        event.setGainOrLossPercent(limit);
        event.setBreachType(breachType);
        event.setThresholdLimitPercent(limit);
        event.setTriggeredAt(LocalDateTime.now());
        return event;
    }
}
