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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
@Transactional(readOnly = true)
public class LivePriceServiceImpl implements LivePriceService {

    private static final Logger logger = LoggerFactory.getLogger(LivePriceServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final ExternalStockPriceClient externalStockPriceClient;
    private final PortfolioServiceClient portfolioServiceClient;
    private final AlertThresholdRepository alertThresholdRepository;
    private final AlertEventProducer alertEventProducer;

    private final Map<String, LivePriceResponse> livePriceCache = new ConcurrentHashMap<>();
    private final Map<String, String> lastAlertedBreachByHolding = new ConcurrentHashMap<>();

    public LivePriceServiceImpl(ExternalStockPriceClient externalStockPriceClient,
                                PortfolioServiceClient portfolioServiceClient,
                                AlertThresholdRepository alertThresholdRepository,
                                AlertEventProducer alertEventProducer) {
        this.externalStockPriceClient = externalStockPriceClient;
        this.portfolioServiceClient = portfolioServiceClient;
        this.alertThresholdRepository = alertThresholdRepository;
        this.alertEventProducer = alertEventProducer;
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
        return response;
    }

    @Override
    public List<LivePriceResponse> syncFromExternalApi() {
        List<StockPriceEvent> events = externalStockPriceClient.fetchLivePrices();
        if (events.isEmpty()) {
            return List.of();
        }
        return events.stream()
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
        String stateKey = threshold.getUserId() + ":" + threshold.getStockId();

        if (threshold.getStatus() == ThresholdStatus.INACTIVE) {
            logger.debug("Skipping threshold check for user='{}', ticker='{}' (status=INACTIVE)",
                    threshold.getUserId(), tickerSymbol);
            lastAlertedBreachByHolding.remove(stateKey);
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

        if (holding == null || holding.buyPrice() == null || holding.buyPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        BigDecimal buyPrice = holding.buyPrice();
        BigDecimal changePercent = currentPrice.subtract(buyPrice)
                .divide(buyPrice, 6, RoundingMode.HALF_UP)
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal qty = BigDecimal.valueOf(holding.quantity());
        BigDecimal gainOrLossAmount = currentPrice.subtract(buyPrice)
                .multiply(qty)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal upperLimit = threshold.getUpperThresholdPercent();
        BigDecimal lowerLimit = threshold.getLowerThresholdPercent();

        if (upperLimit.compareTo(BigDecimal.ZERO) > 0 && changePercent.compareTo(upperLimit) >= 0) {
            BigDecimal targetPrice = computeTargetPrice(buyPrice, upperLimit);
            String msg = String.format(
                    "UPPER THRESHOLD CROSSED: %s reached %s (+%s%% vs buyPrice %s, upper limit +%s%% / target %s).",
                    tickerSymbol, currentPrice, changePercent, buyPrice, upperLimit, targetPrice);

            auditLogger.info("ACTION=THRESHOLD_CHECK | STATUS=UPPER_CROSSED | userId='{}' | ticker='{}' | change={}% | upperLimit=+{}%",
                    threshold.getUserId(), tickerSymbol, changePercent, upperLimit);

            triggerAlertIfNewBreach(stateKey, "UPPER_CROSSED", threshold, holding,
                    currentPrice, gainOrLossAmount, changePercent, upperLimit, targetPrice, msg, now);

        } else if (lowerLimit.compareTo(BigDecimal.ZERO) < 0 && changePercent.compareTo(lowerLimit) <= 0) {
            BigDecimal targetPrice = computeTargetPrice(buyPrice, lowerLimit);
            String msg = String.format(
                    "LOWER THRESHOLD CROSSED: %s dropped to %s (%s%% vs buyPrice %s, lower limit %s%% / target %s).",
                    tickerSymbol, currentPrice, changePercent, buyPrice, lowerLimit, targetPrice);

            auditLogger.info("ACTION=THRESHOLD_CHECK | STATUS=LOWER_CROSSED | userId='{}' | ticker='{}' | change={}% | lowerLimit={}%",
                    threshold.getUserId(), tickerSymbol, changePercent, lowerLimit);

            triggerAlertIfNewBreach(stateKey, "LOWER_CROSSED", threshold, holding,
                    currentPrice, gainOrLossAmount, changePercent, lowerLimit, targetPrice, msg, now);
        } else {
            lastAlertedBreachByHolding.remove(stateKey);
        }
    }

    private void triggerAlertIfNewBreach(
            String stateKey,
            String breachType,
            AlertThreshold threshold,
            HoldingInfo holding,
            BigDecimal currentPrice,
            BigDecimal gainOrLossAmount,
            BigDecimal changePercent,
            BigDecimal thresholdLimitPercent,
            BigDecimal targetPrice,
            String alertMessage,
            LocalDateTime now) {

        String previousBreach = lastAlertedBreachByHolding.get(stateKey);
        if (breachType.equals(previousBreach)) {
            logger.debug("Duplicate {} alert suppressed for key='{}'", breachType, stateKey);
            return;
        }

        String recipientEmail = resolveRecipientEmail(threshold.getUserId());
        if (recipientEmail == null) {
            logger.warn("Cannot send threshold email - no email resolved for userId='{}'", threshold.getUserId());
            return;
        }

        ThresholdAlertEvent alertEvent = new ThresholdAlertEvent();
        alertEvent.setEventId(UUID.randomUUID().toString());
        alertEvent.setUserId(threshold.getUserId());
        alertEvent.setRecipientEmail(recipientEmail);
        alertEvent.setStockId(threshold.getStockId() != null ? threshold.getStockId() : holding.stockId());
        alertEvent.setTickerSymbol(holding.tickerSymbol());
        alertEvent.setCompanyName(holding.companyName());
        alertEvent.setQuantity(holding.quantity());
        alertEvent.setBuyPrice(holding.buyPrice().setScale(2, RoundingMode.HALF_UP));
        alertEvent.setCurrentPrice(currentPrice);
        alertEvent.setGainOrLossAmount(gainOrLossAmount);
        alertEvent.setGainOrLossPercent(changePercent);
        alertEvent.setBreachType(breachType);
        alertEvent.setThresholdLimitPercent(thresholdLimitPercent);
        alertEvent.setTargetPrice(targetPrice);
        alertEvent.setAlertMessage(alertMessage);
        alertEvent.setTriggeredAt(now);

        lastAlertedBreachByHolding.put(stateKey, breachType);
        alertEventProducer.publishThresholdAlert(alertEvent);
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
