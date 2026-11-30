package com.portfolio.alert.dto;

import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.exception.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DtoAndEntityTest {

    @Test
    @DisplayName("Test DTOs and AlertThreshold Entity getters/setters/toString")
    void testEntityAndDtos() {
        LocalDateTime now = LocalDateTime.now();
        AlertThreshold threshold = new AlertThreshold(1L, "u1", "INFY", new BigDecimal("5.00"), new BigDecimal("-3.00"), now, now);

        assertEquals(1L, threshold.getId());
        assertEquals("u1", threshold.getUserId());
        assertEquals("INFY", threshold.getStockSymbol());
        assertEquals(new BigDecimal("5.00"), threshold.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-3.00"), threshold.getLowerThresholdPercent());
        assertNotNull(threshold.getCreatedAt());
        assertNotNull(threshold.getUpdatedAt());
        assertTrue(threshold.toString().contains("INFY"));

        threshold.setId(2L);
        threshold.setUserId("u2");
        threshold.setStockSymbol("TCS");
        threshold.setUpperThresholdPercent(new BigDecimal("10.00"));
        threshold.setLowerThresholdPercent(new BigDecimal("-5.00"));
        threshold.setCreatedAt(now);
        threshold.setUpdatedAt(now);
        assertEquals(2L, threshold.getId());

        ThresholdResponse response = new ThresholdResponse(1L, "u1", "INFY", new BigDecimal("5.00"), new BigDecimal("-3.00"), now, now);
        assertEquals("INFY", response.getStockSymbol());
        response.setId(3L);
        response.setUserId("u3");
        response.setStockSymbol("WIPRO");
        response.setUpperThresholdPercent(new BigDecimal("6.00"));
        response.setLowerThresholdPercent(new BigDecimal("-2.00"));
        response.setCreatedAt(now);
        response.setUpdatedAt(now);
        assertEquals(3L, response.getId());


        CreateThresholdRequest req = new CreateThresholdRequest();
        req.setUserId("u1");
        req.setStockSymbol("INFY");
        req.setUpperThresholdPercent(new BigDecimal("5.00"));
        req.setLowerThresholdPercent(new BigDecimal("-3.00"));
        assertEquals("INFY", req.getStockSymbol());

        UpdateThresholdRequest updateReq = new UpdateThresholdRequest();
        updateReq.setUpperThresholdPercent(new BigDecimal("6.00"));
        updateReq.setLowerThresholdPercent(new BigDecimal("-4.00"));
        assertEquals(new BigDecimal("6.00"), updateReq.getUpperThresholdPercent());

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
