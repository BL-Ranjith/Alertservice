package com.portfolio.alert.controller;

import com.portfolio.alert.constants.ApiConstants;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.PortfolioSummaryDto;
import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.dto.StockValuationDto;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.kafka.StockPriceProducer;
import com.portfolio.alert.service.LivePriceService;
import com.portfolio.alert.service.PortfolioValuationService;
import com.portfolio.alert.util.ThresholdHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST Controller for US9 Real-time Portfolio Monitoring and Kafka Live Stock Price Feeds.
 */
@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION2 + "/portfolio")
@Tag(name = "Portfolio Monitoring & Live Prices (US9)", description = "Real-time portfolio valuation, Kafka price feed, and breach simulation")
public class PortfolioMonitoringController {

    private static final Logger logger = LoggerFactory.getLogger(PortfolioMonitoringController.class);

    private final PortfolioValuationService portfolioValuationService;
    private final LivePriceService livePriceService;
    private final StockPriceProducer stockPriceProducer;

    public PortfolioMonitoringController(PortfolioValuationService portfolioValuationService,
                                       LivePriceService livePriceService,
                                       StockPriceProducer stockPriceProducer) {
        this.portfolioValuationService = portfolioValuationService;
        this.livePriceService = livePriceService;
        this.stockPriceProducer = stockPriceProducer;
    }

    /**
     * Get real-time portfolio valuation, per-stock gain/loss, overall gain/loss, and threshold status for a user.
     */
    @GetMapping("/{userId}")
    public ResponseEntity<PortfolioSummaryDto> getPortfolioSummary(
            @PathVariable String userId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for portfolio valuation of user='{}'",
                httpRequest.getRequestURI(), userId);

        PortfolioSummaryDto summary = portfolioValuationService.getPortfolioSummary(userId);

        logger.info("Completed REST GET [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(summary);
    }

    /**
     * Get real-time valuation and threshold crossing status for a single stock in a user's portfolio.
     */
    @GetMapping("/{userId}/stocks/{stockId}")
    public ResponseEntity<StockValuationDto> getStockValuation(
            @PathVariable String userId,
            @PathVariable Long stockId,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, userId);

        logger.info("Incoming REST GET [{}] for user='{}', stockId={}",
                httpRequest.getRequestURI(), userId, stockId);

        StockValuationDto valuation = portfolioValuationService.getStockValuation(userId, stockId);

        logger.info("Completed REST GET [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(valuation);
    }

    /**
     * Publish a simulated/test live stock price event to Kafka (`stock-prices` topic) for Postman testing.
     */
    @PostMapping("/market-prices/publish")
    public ResponseEntity<LivePriceResponse> publishLivePriceToKafka(
            @Valid @RequestBody StockPriceEvent event,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(event.getTickerSymbol());
        LocalDateTime eventTime = event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now();

        logger.info("Incoming REST POST [{}] - publishing live price to Kafka: ticker='{}', price={}",
                httpRequest.getRequestURI(), normalizedTicker, event.getPrice());

        String publishMessage = stockPriceProducer.publishStockPrice(
                new StockPriceEvent(normalizedTicker, event.getPrice(), eventTime));

        LivePriceResponse response = new LivePriceResponse(
                publishMessage,
                normalizedTicker,
                null,
                event.getPrice(),
                eventTime,
                LocalDateTime.now()
        );

        logger.info("Completed REST POST [{}] with status=202 Accepted in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return new ResponseEntity<>(response, HttpStatus.ACCEPTED);
    }

    /**
     * Record a simulated live stock price directly (useful in Swagger UI to test threshold breach -> RabbitMQ -> email even if Kafka is offline).
     */
    @PostMapping("/market-prices/simulate")
    @Operation(summary = "Simulate live stock price update (bypasses Kafka)", description = "Updates live price cache and evaluates ACTIVE thresholds immediately.")
    public ResponseEntity<LivePriceResponse> simulateLivePrice(
            @Valid @RequestBody StockPriceEvent event,
            HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        logger.info("Incoming REST POST [{}] - simulating live price: ticker='{}', price={}",
                httpRequest.getRequestURI(), event.getTickerSymbol(), event.getPrice());

        LivePriceResponse response = livePriceService.recordLivePrice(event);

        logger.info("Completed REST POST [{}] with status=200 OK in {}ms",
                httpRequest.getRequestURI(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(response);
    }

    /**
     * Trigger immediate fetch of live NSE stock prices from the friend's external API
     * (`http://10.7.60.155:8082/api/stocks/prices`) and evaluate threshold alerts.
     */
    @PostMapping("/market-prices/sync")
    public ResponseEntity<List<LivePriceResponse>> syncLivePricesFromFriendApi(HttpServletRequest httpRequest) {
        long startTime = System.currentTimeMillis();
        logger.info("Incoming REST POST [{}] - syncing live prices from external stock API", httpRequest.getRequestURI());

        List<LivePriceResponse> updated = livePriceService.syncFromExternalApi();

        logger.info("Completed REST POST [{}] with status=200 OK, synced={} in {}ms",
                httpRequest.getRequestURI(), updated.size(), System.currentTimeMillis() - startTime);
        return ResponseEntity.ok(updated);
    }

    /**
     * List all latest live stock prices consumed from external stock API / Kafka.
     */
    @GetMapping("/market-prices")
    public ResponseEntity<List<LivePriceResponse>> getAllLivePrices(HttpServletRequest httpRequest) {
        logger.info("Incoming REST GET [{}] - fetching all live prices", httpRequest.getRequestURI());
        return ResponseEntity.ok(livePriceService.getAllLatestPrices());
    }

    /**
     * Get the latest live stock price consumed from Kafka for a specific ticker symbol.
     */
    @GetMapping("/market-prices/{tickerSymbol}")
    public ResponseEntity<LivePriceResponse> getLivePriceByTicker(
            @PathVariable String tickerSymbol,
            HttpServletRequest httpRequest) {
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(tickerSymbol);
        logger.info("Incoming REST GET [{}] - fetching live price for ticker='{}'",
                httpRequest.getRequestURI(), normalizedTicker);

        LivePriceResponse price = livePriceService.getLatestPrice(normalizedTicker)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No live stock price received yet for ticker '" + normalizedTicker + "'"));

        return ResponseEntity.ok(price);
    }
}
