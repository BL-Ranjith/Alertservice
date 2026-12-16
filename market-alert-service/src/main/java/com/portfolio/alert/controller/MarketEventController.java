package com.portfolio.alert.controller;

import com.portfolio.alert.constants.ApiConstants;
import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.EventSeverity;
import com.portfolio.alert.entity.MarketEventCategory;
import com.portfolio.alert.entity.MarketEventStatus;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.MarketEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * REST + SSE Controller for US12 Intelligent Market Event Detection and Predictive Alerts.
 */
@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION + "/market-events")
@Tag(name = "Market Events (US12)", description = "Intelligent detection of unusual price movements, volume spikes, and volatility surges")
public class MarketEventController {

    private static final Logger logger = LoggerFactory.getLogger(MarketEventController.class);

    private final MarketEventService marketEventService;

    public MarketEventController(MarketEventService marketEventService) {
        this.marketEventService = marketEventService;
    }

    @GetMapping("/users/{userId}")
    @Operation(
            summary = "Get Market Events dashboard for a user",
            description = "Returns KPI summary counts, filtered events (category, severity, ticker, status), and notification preferences."
    )
    public ResponseEntity<MarketEventDashboardResponse> getMarketEventsDashboard(
            @PathVariable String userId,
            @RequestParam(name = "category", required = false) MarketEventCategory category,
            @RequestParam(name = "severity", required = false) EventSeverity severity,
            @RequestParam(name = "ticker", required = false) String ticker,
            @RequestParam(name = "status", required = false) MarketEventStatus status,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}' (category={}, severity={}, ticker={}, status={})",
                httpRequest.getRequestURI(), userId, category, severity, ticker, status);
        MarketEventDashboardResponse response = marketEventService.getDashboard(userId, category, severity, ticker, status);
        logger.info("Completed REST GET [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/users/{userId}/{eventId}")
    @Operation(summary = "Get full details of a detected market event")
    public ResponseEntity<MarketEventResponse> getMarketEventDetail(
            @PathVariable String userId,
            @PathVariable Long eventId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST GET [{}] for user='{}', eventId={}", httpRequest.getRequestURI(), userId, eventId);
        return ResponseEntity.ok(marketEventService.getEventDetail(userId, eventId));
    }

    @RequestMapping(value = "/users/{userId}/{eventId}/read", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @Operation(summary = "Mark a market event as read")
    public ResponseEntity<MarketEventResponse> markAsRead(
            @PathVariable String userId,
            @PathVariable Long eventId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST {} [{}] for user='{}', eventId={}",
                httpRequest.getMethod(), httpRequest.getRequestURI(), userId, eventId);
        return ResponseEntity.ok(marketEventService.markAsRead(userId, eventId));
    }

    @RequestMapping(value = "/users/{userId}/{eventId}/acknowledge", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @Operation(summary = "Acknowledge a market event")
    public ResponseEntity<MarketEventResponse> acknowledgeEvent(
            @PathVariable String userId,
            @PathVariable Long eventId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST {} [{}] for user='{}', eventId={}",
                httpRequest.getMethod(), httpRequest.getRequestURI(), userId, eventId);
        return ResponseEntity.ok(marketEventService.acknowledgeEvent(userId, eventId));
    }

    @PutMapping("/users/{userId}/read-all")
    @Operation(summary = "Mark all unread market events as read for a user")
    public ResponseEntity<Map<String, Object>> markAllAsRead(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST PUT [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        return ResponseEntity.ok(marketEventService.markAllAsRead(userId));
    }

    @RequestMapping(value = "/users/{userId}", method = {RequestMethod.DELETE, RequestMethod.PUT})
    @Operation(summary = "Clear all market events for a user")
    public ResponseEntity<Map<String, Object>> clearAllEvents(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST {} [{}] for user='{}'",
                httpRequest.getMethod(), httpRequest.getRequestURI(), userId);
        return ResponseEntity.ok(marketEventService.clearAllEvents(userId));
    }

    @DeleteMapping("/users/{userId}/{eventId}")
    @Operation(summary = "Clear a single market event by ID")
    public ResponseEntity<Map<String, Object>> clearEventById(
            @PathVariable String userId,
            @PathVariable Long eventId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST DELETE [{}] for user='{}', eventId={}",
                httpRequest.getRequestURI(), userId, eventId);
        return ResponseEntity.ok(marketEventService.clearEventById(userId, eventId));
    }

    @GetMapping("/users/{userId}/preferences")
    @Operation(summary = "Get market event notification preferences for a user")
    public ResponseEntity<MarketEventPreferenceResponse> getPreferences(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST GET [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        return ResponseEntity.ok(marketEventService.getPreferences(userId));
    }

    @PutMapping("/users/{userId}/preferences")
    @Operation(summary = "Update market event categories, minimum severity, email/push settings, and cooldown")
    public ResponseEntity<MarketEventPreferenceResponse> updatePreferences(
            @PathVariable String userId,
            @Valid @RequestBody MarketEventPreferenceRequest request,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST PUT [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        return ResponseEntity.ok(marketEventService.updatePreferences(userId, request));
    }

    @GetMapping(value = "/users/{userId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Stream live US12 market events via Server-Sent Events (SSE)")
    public SseEmitter streamMarketEvents(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        logger.info("Incoming SSE subscription [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        return marketEventService.subscribe(userId);
    }

    @PostMapping("/ingest")
    @Operation(
            summary = "Ingest/simulate a market price & volume tick for US12 event detection",
            description = "Evaluates price movement, volume spike, and rolling volatility rules with out-of-order & cooldown protection."
    )
    public ResponseEntity<MarketTickIngestResponse> ingestMarketTick(
            @RequestBody StockPriceEvent event,
            HttpServletRequest httpRequest) {
        logger.info("Incoming REST POST [{}] for ticker='{}', price={}, volume={}",
                httpRequest.getRequestURI(),
                event != null ? event.getTickerSymbol() : null,
                event != null ? event.getPrice() : null,
                event != null ? event.getVolume() : null);
        return ResponseEntity.ok(marketEventService.processMarketTick(event));
    }

    @PostMapping("/users/{userId}/demo-seed")
    @Operation(
            summary = "Run simulated market feed ticks for a user's portfolio stocks",
            description = "Feeds baseline + unusual price, volume, and volatility ticks through the US12 detector for testing."
    )
    public ResponseEntity<Map<String, Object>> triggerDemoSignals(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);
        logger.info("Incoming REST POST [{}] for user='{}'", httpRequest.getRequestURI(), userId);
        List<MarketEventResponse> events = marketEventService.triggerDemoSignals(userId);
        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "generatedCount", events.size(),
                "events", events
        ));
    }
}
