package com.portfolio.alert.dto;

import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DtoAndEntityTest {

    @Test
    @DisplayName("Test DTOs and AlertThreshold Entity getters/setters/defaults/toString")
    void testEntityAndDtos() {
        AlertThreshold defaultThreshold = new AlertThreshold();
        assertEquals(new BigDecimal("0.00"), defaultThreshold.getUpperThresholdPercent());
        assertEquals(new BigDecimal("0.00"), defaultThreshold.getLowerThresholdPercent());

        LocalDateTime now = LocalDateTime.now();
        AlertThreshold threshold = new AlertThreshold(
                1L, "u1@example.com", 10L, "INFY",
                new BigDecimal("5.00"), new BigDecimal("-3.00"), now, now
        );

        assertEquals(1L, threshold.getId());
        assertEquals("u1@example.com", threshold.getUserId());
        assertEquals(10L, threshold.getStockId());
        assertEquals("INFY", threshold.getTickerSymbol());
        assertEquals(new BigDecimal("5.00"), threshold.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-3.00"), threshold.getLowerThresholdPercent());
        assertNotNull(threshold.getCreatedAt());
        assertNotNull(threshold.getUpdatedAt());
        assertTrue(threshold.toString().contains("INFY"));

        threshold.setId(2L);
        threshold.setUserId("u2@example.com");
        threshold.setStockId(20L);
        threshold.setTickerSymbol("TCS");
        threshold.setUpperThresholdPercent(new BigDecimal("10.00"));
        threshold.setLowerThresholdPercent(new BigDecimal("-5.00"));
        threshold.setCreatedAt(now);
        threshold.setUpdatedAt(now);
        assertEquals(2L, threshold.getId());
        assertEquals(20L, threshold.getStockId());

        ThresholdResponse response = new ThresholdResponse(
                "Created", 1L, "u1@example.com", 10L, "INFY",
                new BigDecimal("5.00"), new BigDecimal("-3.00"), true, true, now, now
        );
        assertEquals("Created", response.getMessage());
        assertEquals("INFY", response.getTickerSymbol());
        assertEquals(10L, response.getStockId());
        assertTrue(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());
        response.setMessage("Updated");
        response.setId(3L);
        response.setUserId("u3@example.com");
        response.setStockId(30L);
        response.setTickerSymbol("WIPRO");
        response.setUpperThresholdPercent(new BigDecimal("0.00"));
        response.setLowerThresholdPercent(new BigDecimal("-2.00"));
        response.setUpperAlertEnabled(false);
        response.setLowerAlertEnabled(true);
        response.setCreatedAt(now);
        response.setUpdatedAt(now);
        assertEquals("Updated", response.getMessage());
        assertEquals(3L, response.getId());
        assertEquals(30L, response.getStockId());
        assertFalse(response.isUpperAlertEnabled());
        assertTrue(response.isLowerAlertEnabled());

        UserThresholdsResponse listRes = new UserThresholdsResponse();
        listRes.setMessage("Found 1");
        listRes.setUserId("u1@example.com");
        listRes.setCount(1);
        listRes.setThresholds(List.of(response));
        assertEquals("Found 1", listRes.getMessage());
        assertEquals("u1@example.com", listRes.getUserId());
        assertEquals(1, listRes.getCount());
        assertEquals(1, listRes.getThresholds().size());

        DeleteThresholdResponse delRes = new DeleteThresholdResponse();
        delRes.setMessage("Deleted");
        delRes.setDeletedThresholdId(1L);
        delRes.setUserId("u1@example.com");
        delRes.setStockId(10L);
        delRes.setTickerSymbol("INFY");
        delRes.setTimestamp(now);
        assertEquals("Deleted", delRes.getMessage());
        assertEquals(1L, delRes.getDeletedThresholdId());
        assertEquals("u1@example.com", delRes.getUserId());
        assertEquals(10L, delRes.getStockId());
        assertEquals("INFY", delRes.getTickerSymbol());
        assertEquals(now, delRes.getTimestamp());

        CreateThresholdRequest req = new CreateThresholdRequest();
        req.setUserId("u1@example.com");
        req.setTickerSymbol("INFY");
        req.setUpperThresholdPercent(new BigDecimal("5.00"));
        req.setLowerThresholdPercent(new BigDecimal("-3.00"));
        assertEquals("INFY", req.getTickerSymbol());
        assertEquals("u1@example.com", req.getUserId());

        UpdateThresholdRequest updateReq = new UpdateThresholdRequest();
        assertTrue(updateReq.isLowerThresholdNonZero());
        updateReq.setUpperThresholdPercent(new BigDecimal("6.00"));
        updateReq.setLowerThresholdPercent(new BigDecimal("-4.00"));
        assertEquals(new BigDecimal("6.00"), updateReq.getUpperThresholdPercent());
        assertTrue(updateReq.isLowerThresholdNonZero());
        updateReq.setStatus(ThresholdStatus.INACTIVE);
        assertEquals(ThresholdStatus.INACTIVE, updateReq.getStatus());
        updateReq.setLowerThresholdPercent(BigDecimal.ZERO);
        assertFalse(updateReq.isLowerThresholdNonZero());

        assertEquals(ThresholdStatus.ACTIVE, ThresholdStatus.fromValue("active"));
        assertEquals(ThresholdStatus.INACTIVE, ThresholdStatus.fromValue(" Inactive "));
        assertNull(ThresholdStatus.fromValue(" "));
        assertNull(ThresholdStatus.fromValue(null));

        defaultThreshold.setStatus(ThresholdStatus.INACTIVE);
        assertEquals(ThresholdStatus.INACTIVE, defaultThreshold.getStatus());
        response.setStatus(ThresholdStatus.INACTIVE);
        assertEquals(ThresholdStatus.INACTIVE, response.getStatus());

        ErrorResponse err = new ErrorResponse();
        err.setStatus(500);
        err.setError("Internal");
        err.setMessage("Err");
        err.setPath("/path");
        assertEquals(500, err.getStatus());
        assertNotNull(err.getTimestamp());
    }

    @Test
    @DisplayName("Test GlobalExceptionHandler unhandled exception")
    void testGlobalExceptionHandler() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/alerts/thresholds");

        ResponseEntity<ErrorResponse> res = handler.handleGeneralException(new RuntimeException("Crash"), request);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, res.getStatusCode());
        assertNotNull(res.getBody());
        assertTrue(res.getBody().getMessage().contains("Crash"));
    }
}
