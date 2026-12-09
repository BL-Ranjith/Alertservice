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
     * Change/Update an existing alert threshold (supports updating upper, lower, or both).
     */
    @PutMapping("/users/{userId}/stocks/{stockId}")
    public ResponseEntity<ThresholdResponse> updateThreshold(
            @PathVariable String userId,
            @PathVariable Long stockId,
            @Valid @RequestBody UpdateThresholdRequest request,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST PUT [{}] for user='{}', stockId={} - payload: upper={}, lower={}",
                httpRequest.getRequestURI(), userId, stockId,
                request.getUpperThresholdPercent(), request.getLowerThresholdPercent());

        ThresholdResponse response = thresholdService.updateThreshold(userId, stockId, request);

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
     * Get alert threshold for a specific user and stockId.
     */
    @GetMapping("/users/{userId}/stocks/{stockId}")
    public ResponseEntity<ThresholdResponse> getThresholdByUserAndStock(
            @PathVariable String userId,
            @PathVariable Long stockId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}', stockId={}",
                httpRequest.getRequestURI(), userId, stockId);

        ThresholdResponse response = thresholdService.getThresholdByUserAndStock(userId, stockId);

        logger.info("Completed REST GET [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Delete an alert threshold for a user and stockId and return confirmation JSON.
     */
    @DeleteMapping("/users/{userId}/stocks/{stockId}")
    public ResponseEntity<DeleteThresholdResponse> deleteThreshold(
            @PathVariable String userId,
            @PathVariable Long stockId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST DELETE [{}] for user='{}', stockId={}",
                httpRequest.getRequestURI(), userId, stockId);

        DeleteThresholdResponse response = thresholdService.deleteThreshold(userId, stockId);

        logger.info("Completed REST DELETE [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }
}
