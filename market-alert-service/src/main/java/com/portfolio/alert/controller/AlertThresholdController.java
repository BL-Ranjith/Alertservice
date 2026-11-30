package com.portfolio.alert.controller;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.dto.UpdateThresholdRequest;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.AlertThresholdService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.portfolio.alert.constants.ApiConstants;
import java.util.List;

@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION + "/alerts/thresholds")
public class AlertThresholdController {

    private static final Logger logger = LoggerFactory.getLogger(AlertThresholdController.class);

    private final AlertThresholdService thresholdService;

    public AlertThresholdController(AlertThresholdService thresholdService) {
        this.thresholdService = thresholdService;
    }

    /**
     * Set a new alert threshold for a user and stock.
     */
    @PostMapping
    public ResponseEntity<ThresholdResponse> setThreshold(
            @Valid @RequestBody CreateThresholdRequest request,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, request.getUserId());
        
        logger.info("Incoming REST POST [{}] from IP={} - payload: userId={}, stock={}, upper=+{}%, lower={}%",
                httpRequest.getRequestURI(), httpRequest.getRemoteAddr(),
                request.getUserId(), request.getStockSymbol(),
                request.getUpperThresholdPercent(), request.getLowerThresholdPercent());

        ThresholdResponse response = thresholdService.setThreshold(request);

        logger.info("Completed REST POST [{}] with status=201 Created in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * Change/Update an existing alert threshold for a specific stock of a user.
     */
    @PutMapping("/users/{userId}/stocks/{stockSymbol}")
    public ResponseEntity<ThresholdResponse> updateThreshold(
            @PathVariable String userId,
            @PathVariable String stockSymbol,
            @Valid @RequestBody UpdateThresholdRequest request,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST PUT [{}] for user='{}', stock='{}' - payload: upper=+{}%, lower={}%",
                httpRequest.getRequestURI(), userId, stockSymbol,
                request.getUpperThresholdPercent(), request.getLowerThresholdPercent());

        ThresholdResponse response = thresholdService.updateThreshold(userId, stockSymbol, request);

        logger.info("Completed REST PUT [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Get all alert thresholds configured for a user.
     */
    @GetMapping("/users/{userId}")
    public ResponseEntity<List<ThresholdResponse>> getThresholdsByUser(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}'", httpRequest.getRequestURI(), userId);

        List<ThresholdResponse> response = thresholdService.getThresholdsByUser(userId);

        logger.info("Completed REST GET [{}] with status=200 OK, count={} in {}ms",
                httpRequest.getRequestURI(), response.size(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Get alert threshold for a specific user and stock.
     */
    @GetMapping("/users/{userId}/stocks/{stockSymbol}")
    public ResponseEntity<ThresholdResponse> getThresholdByUserAndStock(
            @PathVariable String userId,
            @PathVariable String stockSymbol,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}', stock='{}'",
                httpRequest.getRequestURI(), userId, stockSymbol);

        ThresholdResponse response = thresholdService.getThresholdByUserAndStock(userId, stockSymbol);

        logger.info("Completed REST GET [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Delete an alert threshold for a user and stock.
     */
    @DeleteMapping("/users/{userId}/stocks/{stockSymbol}")
    public ResponseEntity<Void> deleteThreshold(
            @PathVariable String userId,
            @PathVariable String stockSymbol,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST DELETE [{}] for user='{}', stock='{}'",
                httpRequest.getRequestURI(), userId, stockSymbol);

        thresholdService.deleteThreshold(userId, stockSymbol);

        logger.info("Completed REST DELETE [{}] with status=204 No Content in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.noContent().build();
    }
}
