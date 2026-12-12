package com.portfolio.alert.controller;

import com.portfolio.alert.constants.ApiConstants;
import com.portfolio.alert.dto.UserAlertHistoryResponse;
import com.portfolio.alert.entity.AlertType;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.AlertHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * REST + SSE Controller exposing live Dispatched Alerts History persisted in `alert_history`
 * (`is_cleared`: 0 = visible in alert history [default], 1 = cleared/deleted).
 */
@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION3 + "/alerts/history")
@Tag(name = "Dispatched Alerts History (US10)", description = "Live feed and history of dispatched alert email notifications")
public class AlertHistoryController {

    private static final Logger logger = LoggerFactory.getLogger(AlertHistoryController.class);

    private final AlertHistoryService alertHistoryService;

    public AlertHistoryController(AlertHistoryService alertHistoryService) {
        this.alertHistoryService = alertHistoryService;
    }

    @GetMapping("/users/{userId}")
    @Operation(
            summary = "Get dispatched alerts history for a user",
            description = "Returns triggered alerts from `alert_history` newest-first where `is_cleared = 0`."
    )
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

    @GetMapping(value = "/users/{userId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            summary = "Stream dispatched alert messages live via SSE",
            description = "Pushes 'initial-alerts' on connect and live 'dispatched-alert' events when emails send."
    )
    public SseEmitter streamDispatchedAlerts(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        logger.info("Incoming SSE subscription [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        return alertHistoryService.subscribe(userId);
    }

    @RequestMapping(
            value = "/users/{userId}",
            method = {RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE}
    )
    @Operation(
            summary = "Clear/update all alert history for a user (sets `is_cleared = 1` in `alert_history`)",
            description = "Accepts PUT, PATCH, or DELETE. Optionally filters by tickerSymbol and alert/alertType (upper/lower) via query params or JSON body."
    )
    public ResponseEntity<Map<String, Object>> clearAlertHistory(
            @PathVariable String userId,
            @RequestParam(name = "tickerSymbol", required = false) String tickerSymbol,
            @RequestParam(name = "alertType", required = false) String alertType,
            @RequestParam(name = "alert", required = false) String alert,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        String resolvedTicker = firstNonBlank(tickerSymbol, bodyValue(body, "tickerSymbol"));
        AlertType resolvedType = parseAlertType(firstNonBlank(alertType, alert,
                bodyValue(body, "alertType"), bodyValue(body, "alert")));

        logger.info("Incoming REST {} [{}] for user='{}', tickerSymbol={}, alertType={}",
                httpRequest.getMethod(), httpRequest.getRequestURI(), userId, resolvedTicker, resolvedType);

        Map<String, Object> response = (resolvedTicker != null && !resolvedTicker.isBlank())
                ? alertHistoryService.deleteAlertHistoryByTicker(userId, resolvedTicker, resolvedType)
                : alertHistoryService.clearAlertHistory(userId);

        logger.info("Completed REST {} [{}] with status=200 OK in {}ms",
                httpRequest.getMethod(), httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    @RequestMapping(
            value = {
                    "/users/{userId}/{tickerSymbol}",
                    "/users/{userId}/tickers/{tickerSymbol}",
                    "/users/{userId}/{tickerSymbol}/{pathAlertType}",
                    "/users/{userId}/tickers/{tickerSymbol}/{pathAlertType}"
            },
            method = {RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE}
    )
    @Operation(
            summary = "Clear/update alert history for a specific tickerSymbol (sets `is_cleared = 1`)",
            description = "Supports PUT, PATCH, DELETE. Pass 'upper' or 'lower' via path, ?alert=upper, ?alertType=upper, or JSON body {\"alert\":\"upper\"}."
    )
    public ResponseEntity<Map<String, Object>> deleteAlertHistoryByTicker(
            @PathVariable String userId,
            @PathVariable String tickerSymbol,
            @PathVariable(name = "pathAlertType", required = false) String pathAlertType,
            @RequestParam(name = "alertType", required = false) String alertType,
            @RequestParam(name = "alert", required = false) String alert,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        AlertType resolvedType = parseAlertType(firstNonBlank(pathAlertType, alertType, alert,
                bodyValue(body, "alertType"), bodyValue(body, "alert")));

        logger.info("Incoming REST {} [{}] for user='{}', ticker='{}', alertType={}",
                httpRequest.getMethod(), httpRequest.getRequestURI(), userId, tickerSymbol, resolvedType);
        Map<String, Object> response = alertHistoryService.deleteAlertHistoryByTicker(userId, tickerSymbol, resolvedType);
        logger.info("Completed REST {} [{}] with status=200 OK in {}ms",
                httpRequest.getMethod(), httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    @RequestMapping(
            value = "/users/{userId}/id/{historyId}",
            method = {RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE}
    )
    @Operation(
            summary = "Clear/update a single alert history row by ID (sets `is_cleared = 1`)",
            description = "Marks a single row in `alert_history` as cleared (`is_cleared = 1`) for the given userId and id."
    )
    public ResponseEntity<Map<String, Object>> clearAlertHistoryById(
            @PathVariable String userId,
            @PathVariable Long historyId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST {} [{}] for user='{}', historyId={}",
                httpRequest.getMethod(), httpRequest.getRequestURI(), userId, historyId);
        Map<String, Object> response = alertHistoryService.clearAlertHistoryById(userId, historyId);
        logger.info("Completed REST {} [{}] with status=200 OK in {}ms",
                httpRequest.getMethod(), httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    private AlertType parseAlertType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase();
        if ("ALL".equals(normalized)) {
            return null;
        }
        if ("UPPER".equals(normalized) || normalized.startsWith("UPPER")) {
            return AlertType.UPPER;
        }
        if ("LOWER".equals(normalized) || normalized.startsWith("LOWER")) {
            return AlertType.LOWER;
        }
        throw new InvalidThresholdException("Invalid alert type '" + raw + "'. Expected UPPER or LOWER.");
    }

    private String bodyValue(Map<String, Object> body, String key) {
        if (body == null) {
            return null;
        }
        Object val = body.get(key);
        return val != null ? val.toString() : null;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
