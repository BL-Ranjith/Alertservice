package com.portfolio.alert.controller;

import com.portfolio.alert.constants.ApiConstants;
import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.UpdateAlertHistoryRequest;
import com.portfolio.alert.dto.UserAlertHistoryResponse;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.AlertHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST Controller for viewing, updating, and deleting triggered alert history rows (US10).
 */
@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION + "/alerts/history")
@Tag(name = "Alert History (US10)", description = "View, edit, and delete triggered upper/lower alert history rows")
public class AlertHistoryController {

    private static final Logger logger = LoggerFactory.getLogger(AlertHistoryController.class);

    private final AlertHistoryService alertHistoryService;

    public AlertHistoryController(AlertHistoryService alertHistoryService) {
        this.alertHistoryService = alertHistoryService;
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Get all triggered alerts for a user", description = "Returns separate UPPER and LOWER triggered rows per stock for display.")
    public ResponseEntity<UserAlertHistoryResponse> getAlertHistoryByUser(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        UserAlertHistoryResponse response = alertHistoryService.getAlertHistoryByUser(userId);
        logger.info("Completed REST GET [{}] with status=200 OK, count={} in {}ms",
                httpRequest.getRequestURI(), response.getCount(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/users/{userId}/stocks/{stockId}")
    @Operation(summary = "Get triggered alerts for a user and stock", description = "Returns up to 2 rows (UPPER and LOWER) for the given user and stockId.")
    public ResponseEntity<UserAlertHistoryResponse> getAlertHistoryByUserAndStock(
            @PathVariable String userId,
            @PathVariable Long stockId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}', stockId={}", httpRequest.getRequestURI(), userId, stockId);
        UserAlertHistoryResponse response = alertHistoryService.getAlertHistoryByUserAndStock(userId, stockId);
        logger.info("Completed REST GET [{}] with status=200 OK, count={} in {}ms",
                httpRequest.getRequestURI(), response.getCount(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a triggered alert history row", description = "Supports frontend Actions -> Edit for alert history rows.")
    public ResponseEntity<AlertHistoryResponse> updateAlertHistory(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAlertHistoryRequest request,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        logger.info("Incoming REST PUT [{}] for historyId={}", httpRequest.getRequestURI(), id);
        AlertHistoryResponse response = alertHistoryService.updateAlertHistory(id, request);
        logger.info("Completed REST PUT [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a triggered alert history row", description = "Supports frontend Actions -> Delete for alert history rows.")
    public ResponseEntity<Map<String, Object>> deleteAlertHistory(
            @PathVariable Long id,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        logger.info("Incoming REST DELETE [{}] for historyId={}", httpRequest.getRequestURI(), id);
        Map<String, Object> response = alertHistoryService.deleteAlertHistory(id);
        logger.info("Completed REST DELETE [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }
}
