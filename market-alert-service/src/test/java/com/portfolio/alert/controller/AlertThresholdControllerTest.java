package com.portfolio.alert.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.dto.UpdateThresholdRequest;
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
import static org.mockito.Mockito.doNothing;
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
    @DisplayName("REST POST: /api/v1/alerts/thresholds - 201 Created on valid input")
    void setThreshold_ReturnsCreated() throws Exception {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
                "TCS",
                new BigDecimal("4.50"),
                new BigDecimal("-2.50")
        );

        ThresholdResponse response = new ThresholdResponse(
                1L,
                "user123",
                "TCS",
                new BigDecimal("4.50"),
                new BigDecimal("-2.50"),
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(thresholdService.setThreshold(any(CreateThresholdRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/alerts/thresholds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.userId").value("user123"))
                .andExpect(jsonPath("$.stockSymbol").value("TCS"))
                .andExpect(jsonPath("$.upperThresholdPercent").value(4.50))
                .andExpect(jsonPath("$.lowerThresholdPercent").value(-2.50));
    }

    @Test
    @DisplayName("REST POST: /api/v1/alerts/thresholds - 400 Bad Request on invalid percentage bounds")
    void setThreshold_InvalidPayload_ReturnsBadRequest() throws Exception {
        // Invalid: lowerThreshold is positive (+2.50) which violates @DecimalMax("-0.01")
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
                "TCS",
                new BigDecimal("4.50"),
                new BigDecimal("2.50")
        );

        mockMvc.perform(post("/api/v1/alerts/thresholds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.lowerThresholdPercent").exists());
    }

    @Test
    @DisplayName("REST POST: /api/v1/alerts/thresholds - 409 Conflict on duplicate threshold")
    void setThreshold_Duplicate_ReturnsConflict() throws Exception {
        CreateThresholdRequest request = new CreateThresholdRequest(
                "user123",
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
    @DisplayName("REST PUT: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockSymbol} - 200 OK")
    void updateThreshold_ReturnsOk() throws Exception {
        UpdateThresholdRequest request = new UpdateThresholdRequest(
                new BigDecimal("6.00"),
                new BigDecimal("-3.50")
        );

        ThresholdResponse response = new ThresholdResponse(
                1L,
                "user123",
                "TCS",
                new BigDecimal("6.00"),
                new BigDecimal("-3.50"),
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(thresholdService.updateThreshold(eq("user123"), eq("TCS"), any(UpdateThresholdRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/alerts/thresholds/users/user123/stocks/TCS")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upperThresholdPercent").value(6.00))
                .andExpect(jsonPath("$.lowerThresholdPercent").value(-3.50));
    }

    @Test
    @DisplayName("REST GET: /api/v1/alerts/thresholds/users/{userId} - 200 OK")
    void getThresholdsByUser_ReturnsOk() throws Exception {
        ThresholdResponse response = new ThresholdResponse(
                1L, "user123", "INFY", new BigDecimal("5.00"), new BigDecimal("-3.00"),
                LocalDateTime.now(), LocalDateTime.now()
        );

        when(thresholdService.getThresholdsByUser("user123")).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/alerts/thresholds/users/user123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stockSymbol").value("INFY"));
    }

    @Test
    @DisplayName("REST GET: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockSymbol} - 404 when not found")
    void getThresholdByUserAndStock_NotFound() throws Exception {
        when(thresholdService.getThresholdByUserAndStock("user123", "WIPRO"))
                .thenThrow(new ResourceNotFoundException("Not found"));

        mockMvc.perform(get("/api/v1/alerts/thresholds/users/user123/stocks/WIPRO"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Not found"));
    }

    @Test
    @DisplayName("REST DELETE: /api/v1/alerts/thresholds/users/{userId}/stocks/{stockSymbol} - 204 No Content")
    void deleteThreshold_ReturnsNoContent() throws Exception {
        doNothing().when(thresholdService).deleteThreshold("user123", "INFY");

        mockMvc.perform(delete("/api/v1/alerts/thresholds/users/user123/stocks/INFY"))
                .andExpect(status().isNoContent());
    }
}
