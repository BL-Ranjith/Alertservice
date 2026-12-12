package com.portfolio.alert.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.DuplicateThresholdException;
import com.portfolio.alert.exception.GlobalExceptionHandler;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.service.AlertThresholdService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AlertThresholdController.class)
@Import(GlobalExceptionHandler.class)
class AlertThresholdControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AlertThresholdService thresholdService;

    @Test
    @DisplayName("REST POST: /api/v1/alerts/thresholds - 201 Created with upperAlertEnabled=true and lowerAlertEnabled=false")
    void setThreshold_ReturnsCreated() throws Exception {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                "TCS",
                new BigDecimal("10.00"),
                null
        );

        ThresholdResponse response = new ThresholdResponse(
                "Threshold created successfully for ticker 'TCS' (stockId=10): upper=+10.00% (alert enabled), lower=0.00% (not set - no alert).",
                1L,
                "user123@example.com",
                10L,
                "TCS",
                new BigDecimal("10.00"),
                new BigDecimal("0.00"),
                true,
                false,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(thresholdService.setThreshold(any(CreateThresholdRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/alerts/thresholds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Threshold created successfully for ticker 'TCS' (stockId=10): upper=+10.00% (alert enabled), lower=0.00% (not set - no alert)."))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.userId").value("user123@example.com"))
                .andExpect(jsonPath("$.stockId").value(10))
                .andExpect(jsonPath("$.tickerSymbol").value("TCS"))
                .andExpect(jsonPath("$.upperThresholdPercent").value(10.00))
                .andExpect(jsonPath("$.lowerThresholdPercent").value(0.00))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.upperAlertEnabled").value(true))
                .andExpect(jsonPath("$.lowerAlertEnabled").value(false));
    }

    @Test
    @DisplayName("REST POST: /api/v1/alerts/thresholds - accepts unsigned lower (10) and converts to -10.00")
    void setThreshold_UnsignedLower_ReturnsCreated() throws Exception {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                "TCS",
                new BigDecimal("10"),
                new BigDecimal("10")
        );

        ThresholdResponse response = new ThresholdResponse(
                "Threshold created successfully for ticker 'TCS' (stockId=10): upper=+10.00% (alert enabled), lower=-10.00% (alert enabled).",
                1L,
                "user123@example.com",
                10L,
                "TCS",
                new BigDecimal("10.00"),
                new BigDecimal("-10.00"),
                true,
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(thresholdService.setThreshold(any(CreateThresholdRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/alerts/thresholds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.upperThresholdPercent").value(10.00))
                .andExpect(jsonPath("$.lowerThresholdPercent").value(-10.00))
                .andExpect(jsonPath("$.upperAlertEnabled").value(true))
                .andExpect(jsonPath("$.lowerAlertEnabled").value(true));
    }

    @Test
    @DisplayName("REST POST: /api/v1/alerts/thresholds - 400 Bad Request on invalid percentage bounds")
    void setThreshold_InvalidPayload_ReturnsBadRequest() throws Exception {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                "TCS",
                new BigDecimal("-1.50"),
                new BigDecimal("150.00")
        );

        mockMvc.perform(post("/api/v1/alerts/thresholds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.upperThresholdPercent").exists())
                .andExpect(jsonPath("$.validationErrors.lowerThresholdPercent").exists());
    }

    @Test
    @DisplayName("REST POST: /api/v1/alerts/thresholds - 409 Conflict on duplicate threshold")
    void setThreshold_Duplicate_ReturnsConflict() throws Exception {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123@example.com",
                "TCS",
                new BigDecimal("4.50"),
                new BigDecimal("-2.50")
        );

        when(thresholdService.setThreshold(any(CreateThresholdRequest.class)))
                .thenThrow(new DuplicateThresholdException("Threshold already exists"));

        mockMvc.perform(post("/api/v1/alerts/thresholds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Threshold already exists"));
    }

    @Test
    @DisplayName("REST PUT: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockId} - 200 OK with message")
    void updateThreshold_ReturnsOk() throws Exception {
        UpdateThresholdRequest request = new UpdateThresholdRequest(
                new BigDecimal("15.00"),
                null
        );

        ThresholdResponse response = new ThresholdResponse(
                "Threshold updated successfully for ticker 'TCS' (stockId=10): upper=+15.00% (alert enabled), lower=-10.00% (alert enabled).",
                1L,
                "user123@example.com",
                10L,
                "TCS",
                new BigDecimal("15.00"),
                new BigDecimal("-10.00"),
                true,
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(thresholdService.updateThreshold(eq("user123@example.com"), eq(10L), any(UpdateThresholdRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123@example.com/stocks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Threshold updated successfully for ticker 'TCS' (stockId=10): upper=+15.00% (alert enabled), lower=-10.00% (alert enabled)."))
                .andExpect(jsonPath("$.upperThresholdPercent").value(15.00))
                .andExpect(jsonPath("$.lowerThresholdPercent").value(-10.00))
                .andExpect(jsonPath("$.upperAlertEnabled").value(true))
                .andExpect(jsonPath("$.lowerAlertEnabled").value(true));
    }

    @Test
    @DisplayName("REST PUT: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockId} - 400 Bad Request when upper or lower is 0")
    void updateThreshold_ZeroValues_ReturnsBadRequest() throws Exception {
        UpdateThresholdRequest zeroUpper = new UpdateThresholdRequest(BigDecimal.ZERO, null);
        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123@example.com/stocks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroUpper)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.upperThresholdPercent").exists());

        UpdateThresholdRequest zeroLower = new UpdateThresholdRequest(null, BigDecimal.ZERO);
        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123@example.com/stocks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroLower)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.lowerThresholdNonZero").exists());
    }

    @Test
    @DisplayName("REST PUT: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockId} - toggles ACTIVE/INACTIVE and rejects invalid status")
    void updateThreshold_StatusOnly_OkAndBadRequest() throws Exception {
        ThresholdResponse inactiveResponse = new ThresholdResponse(
                "Threshold updated successfully for ticker 'TCS' (stockId=10, status=INACTIVE).",
                1L, "user123@example.com", 10L, "TCS",
                new BigDecimal("15.00"), new BigDecimal("-10.00"),
                ThresholdStatus.INACTIVE, false, false,
                LocalDateTime.now(), LocalDateTime.now()
        );

        when(thresholdService.updateThreshold(eq("user123@example.com"), eq(10L), any(UpdateThresholdRequest.class)))
                .thenReturn(inactiveResponse);

        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123@example.com/stocks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Inactive\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"))
                .andExpect(jsonPath("$.upperAlertEnabled").value(false))
                .andExpect(jsonPath("$.lowerAlertEnabled").value(false));

        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123@example.com/stocks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INVALID_STATUS\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("REST GET: /api/v1/alerts/thresholds/users/{userId} - 200 OK with UserThresholdsResponse")
    void getThresholdsByUser_ReturnsOk() throws Exception {
        ThresholdResponse item = new ThresholdResponse(
                "Threshold retrieved successfully.",
                1L, "user123@example.com", 20L, "INFY",
                new BigDecimal("5.00"), new BigDecimal("-3.00"),
                true, true,
                LocalDateTime.now(), LocalDateTime.now()
        );
        UserThresholdsResponse response = new UserThresholdsResponse(
                "Retrieved 1 threshold(s) for user 'user123@example.com'.",
                "user123@example.com",
                1,
                List.of(item)
        );

        when(thresholdService.getThresholdsByUser("user123@example.com")).thenReturn(response);

        mockMvc.perform(get("/api/v1/alerts/thresholds/users/user123@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Retrieved 1 threshold(s) for user 'user123@example.com'."))
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.thresholds[0].stockId").value(20))
                .andExpect(jsonPath("$.thresholds[0].tickerSymbol").value("INFY"))
                .andExpect(jsonPath("$.thresholds[0].upperAlertEnabled").value(true))
                .andExpect(jsonPath("$.thresholds[0].lowerAlertEnabled").value(true));
    }

    @Test
    @DisplayName("REST GET: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockId} - 200 OK")
    void getThresholdByUserAndStock_ReturnsOk() throws Exception {
        ThresholdResponse response = new ThresholdResponse(
                "Threshold retrieved successfully for ticker 'INFY' (stockId=20): upper=+5.00% (alert enabled), lower=0.00% (not set - no alert).",
                1L, "user123@example.com", 20L, "INFY",
                new BigDecimal("5.00"), new BigDecimal("0.00"),
                true, false,
                LocalDateTime.now(), LocalDateTime.now()
        );

        when(thresholdService.getThresholdByUserAndStock("user123@example.com", 20L)).thenReturn(response);

        mockMvc.perform(get("/api/v1/alerts/thresholds/users/user123@example.com/stocks/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Threshold retrieved successfully for ticker 'INFY' (stockId=20): upper=+5.00% (alert enabled), lower=0.00% (not set - no alert)."))
                .andExpect(jsonPath("$.stockId").value(20))
                .andExpect(jsonPath("$.tickerSymbol").value("INFY"))
                .andExpect(jsonPath("$.upperAlertEnabled").value(true))
                .andExpect(jsonPath("$.lowerAlertEnabled").value(false));
    }

    @Test
    @DisplayName("REST GET: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockId} - 404 when not found")
    void getThresholdByUserAndStock_NotFound() throws Exception {
        when(thresholdService.getThresholdByUserAndStock("user123@example.com", 99L))
                .thenThrow(new ResourceNotFoundException("Not found"));

        mockMvc.perform(get("/api/v1/alerts/thresholds/users/user123@example.com/stocks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Not found"));
    }

    @Test
    @DisplayName("REST DELETE: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockId} - 200 OK with message")
    void deleteThreshold_ReturnsOkWithMessage() throws Exception {
        DeleteThresholdResponse response = new DeleteThresholdResponse(
                "Threshold deleted successfully for user 'user123@example.com' and ticker 'INFY' (stockId=20).",
                1L, "user123@example.com", 20L, "INFY", LocalDateTime.now()
        );
        when(thresholdService.deleteThreshold("user123@example.com", 20L)).thenReturn(response);

        mockMvc.perform(delete("/api/v1/alerts/thresholds/users/user123@example.com/stocks/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Threshold deleted successfully for user 'user123@example.com' and ticker 'INFY' (stockId=20)."))
                .andExpect(jsonPath("$.deletedThresholdId").value(1));
    }

    @Test
    @DisplayName("REST PUT/GET/DELETE with tickerSymbol (e.g., RELIANCE) routes to ticker methods")
    void tickerSymbolEndpoints_RouteAndReturnOk() throws Exception {
        ThresholdResponse updated = new ThresholdResponse(
                "Threshold updated successfully for ticker 'RELIANCE' (stockId=1).",
                1L, "user123@example.com", 1L, "RELIANCE",
                new BigDecimal("12.00"), new BigDecimal("-6.00"),
                ThresholdStatus.ACTIVE, true, true,
                LocalDateTime.now(), LocalDateTime.now()
        );
        when(thresholdService.updateThresholdByTicker(eq("user123@example.com"), eq("RELIANCE"), any(UpdateThresholdRequest.class)))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123@example.com/stocks/RELIANCE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upperThresholdPercent\":12.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tickerSymbol").value("RELIANCE"))
                .andExpect(jsonPath("$.stockId").value(1));

        when(thresholdService.getThresholdByUserAndTicker("user123@example.com", "RELIANCE"))
                .thenReturn(updated);
        mockMvc.perform(get("/api/v1/alerts/thresholds/users/user123@example.com/RELIANCE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tickerSymbol").value("RELIANCE"));

        DeleteThresholdResponse del = new DeleteThresholdResponse(
                "Threshold deleted successfully.", 1L, "user123@example.com", 1L, "RELIANCE", LocalDateTime.now());
        when(thresholdService.deleteThresholdByTicker("user123@example.com", "RELIANCE")).thenReturn(del);
        mockMvc.perform(delete("/api/v1/alerts/thresholds/users/user123@example.com/tickers/RELIANCE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tickerSymbol").value("RELIANCE"));
    }
}
