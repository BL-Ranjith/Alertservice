package com.portfolio.alert.controller;

import com.portfolio.alert.constants.ApiConstants;
import com.portfolio.alert.dto.*;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.AlertThresholdService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION + "/alerts/thresholds")
@Tag(name = "Alert Thresholds (US8)", description = "Create, update, view, and delete user stock alert thresholds")
public class AlertThresholdController {

    private static final Logger logger = LoggerFactory.getLogger(AlertThresholdController.class);

    private final AlertThresholdService thresholdService;

    public AlertThresholdController(AlertThresholdService thresholdService) {
        this.thresholdService = thresholdService;
    }

    /**
     * Set a new alert threshold for a user and stock (supports upper, lower, or both).
     */
    @PostMapping
    public ResponseEntity<ThresholdResponse> setThreshold(
            @Valid @RequestBody CreateThresholdRequest request,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, request.getUserId());

        logger.info("Incoming REST POST [{}] from IP={} - payload: userId={}, ticker={}, upper={}, lower={}",
                httpRequest.getRequestURI(), httpRequest.getRemoteAddr(),
                request.getUserId(), request.getTickerSymbol(),
                request.getUpperThresholdPercent(), request.getLowerThresholdPercent());

        ThresholdResponse response = thresholdService.setThreshold(request);

        logger.info("Completed REST POST [{}] with status=201 Created in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * Change/Update an existing alert threshold by stockId OR tickerSymbol (supports updating upper, lower, status, or any combination).
     */
    @PutMapping({
            "/users/{userId}/stocks/{stockOrTicker}",
            "/users/{userId}/tickers/{stockOrTicker}",
            "/users/{userId}/{stockOrTicker}"
    })
    public ResponseEntity<ThresholdResponse> updateThreshold(
            @PathVariable String userId,
            @PathVariable String stockOrTicker,
            @Valid @RequestBody UpdateThresholdRequest request,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST PUT [{}] for user='{}', stockOrTicker='{}' - payload: upper={}, lower={}, status={}",
                httpRequest.getRequestURI(), userId, stockOrTicker,
                request.getUpperThresholdPercent(), request.getLowerThresholdPercent(), request.getStatus());

        ThresholdResponse response = isNumericId(stockOrTicker)
                ? thresholdService.updateThreshold(userId, Long.parseLong(stockOrTicker), request)
                : thresholdService.updateThresholdByTicker(userId, stockOrTicker, request);

        logger.info("Completed REST PUT [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Get all alert thresholds configured for a user.
     */
    @GetMapping("/users/{userId}")
    public ResponseEntity<UserThresholdsResponse> getThresholdsByUser(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}'", httpRequest.getRequestURI(), userId);

        UserThresholdsResponse response = thresholdService.getThresholdsByUser(userId);

        logger.info("Completed REST GET [{}] with status=200 OK, count={} in {}ms",
                httpRequest.getRequestURI(), response.getCount(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Get alert threshold for a specific user and stockId or tickerSymbol.
     */
    @GetMapping({
            "/users/{userId}/stocks/{stockOrTicker}",
            "/users/{userId}/tickers/{stockOrTicker}",
            "/users/{userId}/{stockOrTicker}"
    })
    public ResponseEntity<ThresholdResponse> getThresholdByUserAndStock(
            @PathVariable String userId,
            @PathVariable String stockOrTicker,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}', stockOrTicker='{}'",
                httpRequest.getRequestURI(), userId, stockOrTicker);

        ThresholdResponse response = isNumericId(stockOrTicker)
                ? thresholdService.getThresholdByUserAndStock(userId, Long.parseLong(stockOrTicker))
                : thresholdService.getThresholdByUserAndTicker(userId, stockOrTicker);

        logger.info("Completed REST GET [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Delete an alert threshold for a user by stockId or tickerSymbol and return confirmation JSON.
     */
    @DeleteMapping({
            "/users/{userId}/stocks/{stockOrTicker}",
            "/users/{userId}/tickers/{stockOrTicker}",
            "/users/{userId}/{stockOrTicker}"
    })
    public ResponseEntity<DeleteThresholdResponse> deleteThreshold(
            @PathVariable String userId,
            @PathVariable String stockOrTicker,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST DELETE [{}] for user='{}', stockOrTicker='{}'",
                httpRequest.getRequestURI(), userId, stockOrTicker);

        DeleteThresholdResponse response = isNumericId(stockOrTicker)
                ? thresholdService.deleteThreshold(userId, Long.parseLong(stockOrTicker))
                : thresholdService.deleteThresholdByTicker(userId, stockOrTicker);

        logger.info("Completed REST DELETE [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Delete all alert thresholds for a user (used when user deletes all holdings in portfolio-service).
     */
    @DeleteMapping("/users/{userId}")
    public ResponseEntity<Map<String, Object>> deleteAllThresholdsByUser(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST DELETE [{}] for all thresholds of user='{}'",
                httpRequest.getRequestURI(), userId);

        Map<String, Object> response = thresholdService.deleteAllThresholdsByUser(userId);

        logger.info("Completed REST DELETE [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    private boolean isNumericId(String value) {
        return value != null && value.trim().matches("\\d+");
    }
}
