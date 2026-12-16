package com.portfolio.alert.service;

import com.portfolio.alert.client.ExternalStockPriceClient;
import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.client.PortfolioServiceClient.StockInfo;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.rabbitmq.AlertEventProducer;
import com.portfolio.alert.repository.AlertThresholdRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Stores latest live stock prices in memory (from friend's REST API / Kafka), evaluates
 * profit/loss thresholds via Stream APIs using holdings fetched from portfolio-service,
 * and publishes RabbitMQ email alerts on breach.
 */
@Service
public class LivePriceServiceImpl implements LivePriceService {

    private static final Logger logger = LoggerFactory.getLogger(LivePriceServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final ExternalStockPriceClient externalStockPriceClient;
    private final PortfolioServiceClient portfolioServiceClient;
    private final AlertThresholdRepository alertThresholdRepository;
    private final AlertEventProducer alertEventProducer;
    private final AlertHistoryService alertHistoryService;
    private final MarketEventService marketEventService;

    private final Map<String, LivePriceResponse> livePriceCache = new ConcurrentHashMap<>();

    public LivePriceServiceImpl(ExternalStockPriceClient externalStockPriceClient,
                                PortfolioServiceClient portfolioServiceClient,
                                AlertThresholdRepository alertThresholdRepository,
                                AlertEventProducer alertEventProducer) {
        this(externalStockPriceClient, portfolioServiceClient, alertThresholdRepository, alertEventProducer, null, null);
    }

    public LivePriceServiceImpl(ExternalStockPriceClient externalStockPriceClient,
                                PortfolioServiceClient portfolioServiceClient,
                                AlertThresholdRepository alertThresholdRepository,
                                AlertEventProducer alertEventProducer,
                                AlertHistoryService alertHistoryService) {
        this(externalStockPriceClient, portfolioServiceClient, alertThresholdRepository, alertEventProducer, alertHistoryService, null);
    }

    @Autowired
    public LivePriceServiceImpl(ExternalStockPriceClient externalStockPriceClient,
                                PortfolioServiceClient portfolioServiceClient,
                                AlertThresholdRepository alertThresholdRepository,
                                AlertEventProducer alertEventProducer,
                                AlertHistoryService alertHistoryService,
                                MarketEventService marketEventService) {
        this.externalStockPriceClient = externalStockPriceClient;
        this.portfolioServiceClient = portfolioServiceClient;
        this.alertThresholdRepository = alertThresholdRepository;
        this.alertEventProducer = alertEventProducer;
        this.alertHistoryService = alertHistoryService;
        this.marketEventService = marketEventService;
    }

    @Override
    public LivePriceResponse recordLivePrice(StockPriceEvent event) {
        if (event == null || event.getTickerSymbol() == null || event.getTickerSymbol().isBlank()) {
            throw new InvalidThresholdException("Ticker symbol must not be blank in stock price event.");
        }
        if (event.getPrice() == null || event.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidThresholdException("Live stock price must be greater than 0.");
        }

        String normalizedTicker = ExternalStockPriceClient.normalizeExternalTicker(event.getTickerSymbol());
        BigDecimal scaledPrice = event.getPrice().setScale(2, RoundingMode.HALF_UP);
        LocalDateTime eventTime = event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now();
        LocalDateTime now = LocalDateTime.now();

        Long stockId = portfolioServiceClient.findStockByTickerIfAvailable(normalizedTicker)
                .map(StockInfo::id)
                .orElse(null);

        LivePriceResponse response = new LivePriceResponse(
                "Live price updated for ticker '" + normalizedTicker + "': " + scaledPrice,
                normalizedTicker,
                stockId,
                scaledPrice,
                eventTime,
                now
        );
        livePriceCache.put(normalizedTicker, response);

        auditLogger.info("ACTION=LIVE_PRICE_UPDATE | STATUS=SUCCESS | ticker='{}' | stockId={} | currentPrice={}",
                normalizedTicker, stockId, scaledPrice);

        evaluateThresholdsForTicker(normalizedTicker, scaledPrice, now);
        evaluateMarketEventsSafely(event);
        return response;
    }

    private void evaluateMarketEventsSafely(StockPriceEvent event) {
        if (marketEventService == null) {
            return;
        }
        try {
            marketEventService.processMarketTick(event);
        } catch (Exception ex) {
            logger.warn("US12 market event evaluation failed for ticker='{}': {}",
                    event != null ? event.getTickerSymbol() : null, ex.getMessage());
        }
    }

    @Override
    public List<LivePriceResponse> syncFromExternalApi() {
        List<StockPriceEvent> events = externalStockPriceClient.fetchLivePrices();
        if (events.isEmpty()) {
            return List.of();
        }
        return events.stream()
                .filter(e -> e != null
                        && e.getTickerSymbol() != null && !e.getTickerSymbol().isBlank()
                        && e.getPrice() != null && e.getPrice().compareTo(BigDecimal.ZERO) > 0)
                .map(this::recordLivePrice)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<LivePriceResponse> getLatestPrice(String tickerSymbol) {
        String normalizedTicker = ExternalStockPriceClient.normalizeExternalTicker(tickerSymbol);
        if (normalizedTicker == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(livePriceCache.get(normalizedTicker));
    }

    @Override
    public List<LivePriceResponse> getAllLatestPrices() {
        return new ArrayList<>(livePriceCache.values()).stream()
                .sorted(Comparator.comparing(LivePriceResponse::getTickerSymbol))
                .collect(Collectors.toList());
    }

    private void evaluateThresholdsForTicker(String tickerSymbol, BigDecimal currentPrice, LocalDateTime now) {
        List<AlertThreshold> thresholds = alertThresholdRepository.findByTickerSymbolIgnoreCase(tickerSymbol);
        if (thresholds.isEmpty()) {
            logger.debug("No alert thresholds found for live ticker '{}', skipping evaluation", tickerSymbol);
            return;
        }

        thresholds.forEach(threshold -> evaluateSingleThreshold(threshold, tickerSymbol, currentPrice, now));
    }

    private void evaluateSingleThreshold(AlertThreshold threshold, String tickerSymbol, BigDecimal currentPrice, LocalDateTime now) {
        if (threshold.getStatus() == ThresholdStatus.INACTIVE) {
            logger.debug("Skipping threshold check for user='{}', ticker='{}' (status=INACTIVE)",
                    threshold.getUserId(), tickerSymbol);
            return;
        }

        BigDecimal upperLimit = threshold.getUpperThresholdPercent();
        BigDecimal lowerLimit = threshold.getLowerThresholdPercent();
        boolean upperPending = upperLimit != null
                && upperLimit.compareTo(BigDecimal.ZERO) > 0
                && !threshold.isUpperAlertSent();
        boolean lowerPending = lowerLimit != null
                && lowerLimit.compareTo(BigDecimal.ZERO) < 0
                && !threshold.isLowerAlertSent();

        if (!upperPending && !lowerPending) {
            logger.debug("Skipping threshold check for user='{}', ticker='{}' (no pending thresholds left to alert)",
                    threshold.getUserId(), tickerSymbol);
            return;
        }

        HoldingInfo holding;
        try {
            holding = portfolioServiceClient.getUserHoldings(threshold.getUserId()).stream()
                    .filter(h -> tickerSymbol.equalsIgnoreCase(h.tickerSymbol())
                            || (threshold.getStockId() != null && threshold.getStockId().equals(h.stockId())))
                    .findFirst()
                    .orElse(null);
        } catch (Exception ex) {
            logger.warn("Unable to fetch holdings for user '{}' while evaluating '{}': {}",
                    threshold.getUserId(), tickerSymbol, ex.getMessage());
            return;
        }

        if (holding == null || holding.buyPrice() == null || holding.buyPrice().compareTo(BigDecimal.ZERO) <= 0
                || holding.quantity() == null || holding.quantity() <= 0) {
            return;
        }

        BigDecimal buyPrice = holding.buyPrice();
        BigDecimal changePercent = currentPrice.subtract(buyPrice)
                .divide(buyPrice, 6, RoundingMode.HALF_UP)
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal qty = BigDecimal.valueOf(holding.quantity());
        BigDecimal currentValuation = currentPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gainOrLossAmount = currentPrice.subtract(buyPrice)
                .multiply(qty)
                .setScale(2, RoundingMode.HALF_UP);

        if (upperPending && changePercent.compareTo(upperLimit) >= 0) {
            BigDecimal targetPrice = computeTargetPrice(buyPrice, upperLimit);
            String msg = String.format(
                    "UPPER THRESHOLD CROSSED: %s reached %s (+%s%% vs buyPrice %s, upper limit +%s%% / target %s).",
                    tickerSymbol, currentPrice, changePercent, buyPrice, upperLimit, targetPrice);

            auditLogger.info("ACTION=THRESHOLD_CHECK | STATUS=UPPER_CROSSED | userId='{}' | ticker='{}' | change={}% | upperLimit=+{}%",
                    threshold.getUserId(), tickerSymbol, changePercent, upperLimit);

            ThresholdAlertEvent alertEvent = buildAlertEvent(
                    "UPPER_CROSSED", threshold, holding,
                    currentPrice, currentValuation, gainOrLossAmount, changePercent, upperLimit, targetPrice, msg, now);
            if (alertEvent != null && alertEventProducer.publishThresholdAlert(alertEvent)) {
                threshold.setUpperAlertSent(true);
                threshold.setLastAlertedAt(now);
                alertThresholdRepository.save(threshold);
                recordTriggeredHistorySafely(alertEvent);
            }

        } else if (lowerPending && changePercent.compareTo(lowerLimit) <= 0) {
            BigDecimal targetPrice = computeTargetPrice(buyPrice, lowerLimit);
            String msg = String.format(
                    "LOWER THRESHOLD CROSSED: %s dropped to %s (%s%% vs buyPrice %s, lower limit %s%% / target %s).",
                    tickerSymbol, currentPrice, changePercent, buyPrice, lowerLimit, targetPrice);

            auditLogger.info("ACTION=THRESHOLD_CHECK | STATUS=LOWER_CROSSED | userId='{}' | ticker='{}' | change={}% | lowerLimit={}%",
                    threshold.getUserId(), tickerSymbol, changePercent, lowerLimit);

            ThresholdAlertEvent alertEvent = buildAlertEvent(
                    "LOWER_CROSSED", threshold, holding,
                    currentPrice, currentValuation, gainOrLossAmount, changePercent, lowerLimit, targetPrice, msg, now);
            if (alertEvent != null && alertEventProducer.publishThresholdAlert(alertEvent)) {
                threshold.setLowerAlertSent(true);
                threshold.setLastAlertedAt(now);
                alertThresholdRepository.save(threshold);
                recordTriggeredHistorySafely(alertEvent);
            }
        }
    }

    private void recordTriggeredHistorySafely(ThresholdAlertEvent alertEvent) {
        if (alertHistoryService == null) {
            return;
        }
        try {
            alertHistoryService.recordTriggeredAlert(alertEvent, "TRIGGERED");
        } catch (Exception ex) {
            logger.error("Threshold triggered [eventId='{}'] but failed to insert into alert_history: {}",
                    alertEvent.getEventId(), ex.getMessage(), ex);
        }
    }

    private ThresholdAlertEvent buildAlertEvent(
            String breachType,
            AlertThreshold threshold,
            HoldingInfo holding,
            BigDecimal currentPrice,
            BigDecimal currentValuation,
            BigDecimal gainOrLossAmount,
            BigDecimal changePercent,
            BigDecimal thresholdLimitPercent,
            BigDecimal targetPrice,
            String alertMessage,
            LocalDateTime now) {

        String recipientEmail = resolveRecipientEmail(threshold.getUserId());
        if (recipientEmail == null) {
            logger.warn("Cannot send threshold email - no email resolved for userId='{}'", threshold.getUserId());
            return null;
        }

        ThresholdAlertEvent alertEvent = new ThresholdAlertEvent();
        alertEvent.setEventId(UUID.randomUUID().toString());
        alertEvent.setThresholdId(threshold.getId());
        alertEvent.setUserId(threshold.getUserId());
        alertEvent.setRecipientEmail(recipientEmail);
        alertEvent.setStockId(threshold.getStockId() != null ? threshold.getStockId() : holding.stockId());
        alertEvent.setTickerSymbol(holding.tickerSymbol());
        alertEvent.setCompanyName(holding.companyName());
        alertEvent.setQuantity(holding.quantity());
        alertEvent.setBuyPrice(holding.buyPrice().setScale(2, RoundingMode.HALF_UP));
        alertEvent.setCurrentPrice(currentPrice);
        alertEvent.setCurrentValuation(currentValuation);
        alertEvent.setGainOrLossAmount(gainOrLossAmount);
        alertEvent.setGainOrLossPercent(changePercent);
        alertEvent.setBreachType(breachType);
        alertEvent.setThresholdLimitPercent(thresholdLimitPercent);
        alertEvent.setTargetPrice(targetPrice);
        alertEvent.setAlertMessage(alertMessage);
        alertEvent.setTriggeredAt(now);
        return alertEvent;
    }

    private String resolveRecipientEmail(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        String trimmed = userId.trim();
        return trimmed.contains("@") ? trimmed : null;
    }

    private BigDecimal computeTargetPrice(BigDecimal buyPrice, BigDecimal percent) {
        BigDecimal multiplier = BigDecimal.ONE.add(percent.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return buyPrice.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }
}
