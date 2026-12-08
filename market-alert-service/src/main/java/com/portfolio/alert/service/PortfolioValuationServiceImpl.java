package com.portfolio.alert.service;

import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.PortfolioSummaryDto;
import com.portfolio.alert.dto.StockValuationDto;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertThresholdRepository;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * US9 service computing per-stock and overall real-time portfolio valuation using Java Stream APIs.
 */
@Service
@Transactional(readOnly = true)
public class PortfolioValuationServiceImpl implements PortfolioValuationService {

    private static final Logger logger = LoggerFactory.getLogger(PortfolioValuationServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final PortfolioServiceClient portfolioServiceClient;
    private final AlertThresholdRepository alertThresholdRepository;
    private final LivePriceService livePriceService;

    public PortfolioValuationServiceImpl(PortfolioServiceClient portfolioServiceClient,
                                         AlertThresholdRepository alertThresholdRepository,
                                         LivePriceService livePriceService) {
        this.portfolioServiceClient = portfolioServiceClient;
        this.alertThresholdRepository = alertThresholdRepository;
        this.livePriceService = livePriceService;
    }

    @Override
    public PortfolioSummaryDto getPortfolioSummary(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Computing real-time portfolio valuation for userId='{}'", normalizedUser);

        if (livePriceService.getAllLatestPrices().isEmpty()) {
            livePriceService.syncFromExternalApi();
        }

        List<HoldingInfo> holdings = portfolioServiceClient.getUserHoldings(normalizedUser);
        List<AlertThreshold> userThresholds = alertThresholdRepository.findByUserId(normalizedUser);
        Map<Long, AlertThreshold> thresholdByStockId = userThresholds.stream()
                .filter(t -> t.getStockId() != null)
                .collect(Collectors.toMap(
                        AlertThreshold::getStockId,
                        Function.identity(),
                        (existing, replacement) -> existing
                ));
        Map<String, AlertThreshold> thresholdByTicker = userThresholds.stream()
                .filter(t -> t.getTickerSymbol() != null)
                .collect(Collectors.toMap(
                        t -> t.getTickerSymbol().toUpperCase(),
                        Function.identity(),
                        (existing, replacement) -> existing
                ));

        List<StockValuationDto> stockValuations = holdings.stream()
                .map(holding -> {
                    AlertThreshold matched = holding.stockId() != null
                            ? thresholdByStockId.get(holding.stockId())
                            : null;
                    if (matched == null && holding.tickerSymbol() != null) {
                        matched = thresholdByTicker.get(holding.tickerSymbol().toUpperCase());
                    }
                    return calculateStockValuation(holding, matched);
                })
                .collect(Collectors.toList());

        int totalStocksCount = stockValuations.size();
        int totalQuantity = stockValuations.stream()
                .mapToInt(StockValuationDto::getQuantity)
                .sum();

        BigDecimal totalInvested = stockValuations.stream()
                .map(StockValuationDto::getInvestedAmount)
                .reduce(ZERO_AMOUNT, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal overallCurrentValuation = stockValuations.stream()
                .map(StockValuationDto::getCurrentValuation)
                .reduce(ZERO_AMOUNT, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal overallGainOrLossAmount = overallCurrentValuation
                .subtract(totalInvested)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal overallGainOrLossPercent = computePercent(overallGainOrLossAmount, totalInvested);
        String overallPerformanceStatus = resolvePerformanceStatus(overallGainOrLossAmount);
        long thresholdsCrossedCount = stockValuations.stream()
                .filter(StockValuationDto::isThresholdCrossed)
                .count();

        PortfolioSummaryDto summary = new PortfolioSummaryDto();
        summary.setUserId(normalizedUser);
        summary.setTotalStocksCount(totalStocksCount);
        summary.setTotalQuantity(totalQuantity);
        summary.setTotalInvestedAmount(totalInvested);
        summary.setOverallCurrentValuation(overallCurrentValuation);
        summary.setOverallGainOrLossAmount(overallGainOrLossAmount);
        summary.setOverallGainOrLossPercent(overallGainOrLossPercent);
        summary.setOverallPerformanceStatus(overallPerformanceStatus);
        summary.setThresholdsCrossedCount(thresholdsCrossedCount);
        summary.setEvaluatedAt(LocalDateTime.now());
        summary.setStocks(stockValuations);

        String message = totalStocksCount == 0
                ? String.format("No holdings found for user '%s'.", normalizedUser)
                : String.format(
                        "Portfolio valuation for '%s': %d stock(s), invested=%s, current=%s, %s=%s (%s%%), thresholdsCrossed=%d.",
                        normalizedUser, totalStocksCount, totalInvested, overallCurrentValuation,
                        overallPerformanceStatus, overallGainOrLossAmount, overallGainOrLossPercent, thresholdsCrossedCount);
        summary.setMessage(message);

        auditLogger.info("ACTION=VIEW_PORTFOLIO_VALUATION | STATUS=SUCCESS | userId='{}' | stocksCount={} | totalQuantity={} | invested={} | currentValuation={} | gainOrLoss={} ({}%) | thresholdsCrossed={}",
                normalizedUser, totalStocksCount, totalQuantity, totalInvested, overallCurrentValuation,
                overallGainOrLossAmount, overallGainOrLossPercent, thresholdsCrossedCount);

        return summary;
    }

    @Override
    public StockValuationDto getStockValuation(String userId, Long stockId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Computing real-time stock valuation for userId='{}', stockId={}", normalizedUser, stockId);

        HoldingInfo holding = portfolioServiceClient.getUserHoldings(normalizedUser).stream()
                .filter(h -> stockId.equals(h.stockId()))
                .findFirst()
                .orElseThrow(() -> {
                    logger.warn("Stock valuation rejected - holding not found: userId='{}', stockId={}",
                            normalizedUser, stockId);
                    return new ResourceNotFoundException(
                            "No holding found for user '" + normalizedUser + "' and stockId '" + stockId + "'");
                });

        AlertThreshold threshold = alertThresholdRepository
                .findByUserIdAndStockId(normalizedUser, stockId)
                .orElse(null);

        StockValuationDto valuation = calculateStockValuation(holding, threshold);

        auditLogger.info("ACTION=VIEW_STOCK_VALUATION | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | buyPrice={} | currentPrice={} | valuation={} | gainOrLoss={} ({}%) | thresholdStatus={}",
                normalizedUser, stockId, valuation.getTickerSymbol(), valuation.getBuyPrice(),
                valuation.getCurrentPrice(), valuation.getCurrentValuation(),
                valuation.getGainOrLossAmount(), valuation.getGainOrLossPercent(), valuation.getThresholdStatus());

        return valuation;
    }

    private StockValuationDto calculateStockValuation(HoldingInfo holding, AlertThreshold threshold) {
        BigDecimal buyPrice = holding.buyPrice().setScale(2, RoundingMode.HALF_UP);
        int quantity = holding.quantity();

        Optional<LivePriceResponse> livePriceOpt = livePriceService.getLatestPrice(holding.tickerSymbol());
        boolean liveAvailable;
        BigDecimal currentPrice;
        String priceSource;
        LocalDateTime priceTimestamp;

        if (livePriceOpt.isPresent()) {
            liveAvailable = true;
            currentPrice = livePriceOpt.get().getCurrentPrice().setScale(2, RoundingMode.HALF_UP);
            priceSource = "KAFKA_LIVE";
            priceTimestamp = livePriceOpt.get().getEventTimestamp();
        } else if (holding.livePrice() != null && holding.livePrice().compareTo(BigDecimal.ZERO) > 0) {
            liveAvailable = true;
            currentPrice = holding.livePrice().setScale(2, RoundingMode.HALF_UP);
            priceSource = "PORTFOLIO_SERVICE";
            priceTimestamp = null;
        } else {
            liveAvailable = false;
            currentPrice = buyPrice;
            priceSource = "BUY_PRICE_FALLBACK";
            priceTimestamp = null;
        }

        BigDecimal qtyDecimal = BigDecimal.valueOf(quantity);
        BigDecimal investedAmount = buyPrice.multiply(qtyDecimal).setScale(2, RoundingMode.HALF_UP);
        BigDecimal currentValuation = currentPrice.multiply(qtyDecimal).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gainOrLossAmount = currentValuation.subtract(investedAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gainOrLossPercent = computePercent(currentPrice.subtract(buyPrice), buyPrice);

        StockValuationDto dto = new StockValuationDto();
        dto.setHoldingId(holding.id());
        dto.setStockId(holding.stockId());
        dto.setTickerSymbol(holding.tickerSymbol());
        dto.setCompanyName(holding.companyName());
        dto.setExchange(holding.exchange());
        dto.setSector(holding.sector());
        dto.setQuantity(quantity);
        dto.setBuyPrice(buyPrice);
        dto.setCurrentPrice(currentPrice);
        dto.setLivePriceAvailable(liveAvailable);
        dto.setPriceSource(priceSource);
        dto.setPriceTimestamp(priceTimestamp);
        dto.setInvestedAmount(investedAmount);
        dto.setCurrentValuation(currentValuation);
        dto.setGainOrLossAmount(gainOrLossAmount);
        dto.setGainOrLossPercent(gainOrLossPercent);
        dto.setPerformanceStatus(resolvePerformanceStatus(gainOrLossAmount));

        evaluateThresholdStatus(dto, threshold, buyPrice, currentPrice, gainOrLossPercent, liveAvailable);
        return dto;
    }

    private void evaluateThresholdStatus(
            StockValuationDto dto,
            AlertThreshold threshold,
            BigDecimal buyPrice,
            BigDecimal currentPrice,
            BigDecimal gainOrLossPercent,
            boolean liveAvailable) {

        if (threshold == null) {
            dto.setThresholdCrossed(false);
            dto.setThresholdStatus("NOT_CONFIGURED");
            dto.setThresholdMessage("No alert threshold configured for this stock.");
            return;
        }

        BigDecimal upperPercent = threshold.getUpperThresholdPercent();
        BigDecimal lowerPercent = threshold.getLowerThresholdPercent();
        dto.setUpperThresholdPercent(upperPercent);
        dto.setLowerThresholdPercent(lowerPercent);

        boolean upperEnabled = upperPercent != null && upperPercent.compareTo(BigDecimal.ZERO) > 0;
        boolean lowerEnabled = lowerPercent != null && lowerPercent.compareTo(BigDecimal.ZERO) < 0;

        if (upperEnabled) {
            dto.setUpperTargetPrice(computeTargetPrice(buyPrice, upperPercent));
        }
        if (lowerEnabled) {
            dto.setLowerTargetPrice(computeTargetPrice(buyPrice, lowerPercent));
        }

        if (!upperEnabled && !lowerEnabled) {
            dto.setThresholdCrossed(false);
            dto.setThresholdStatus("NOT_CONFIGURED");
            dto.setThresholdMessage("Alert thresholds are both 0.00% (disabled).");
            return;
        }

        if (threshold.getStatus() == ThresholdStatus.INACTIVE) {
            dto.setThresholdCrossed(false);
            dto.setThresholdStatus("INACTIVE");
            dto.setThresholdMessage("Alert threshold is INACTIVE (alerts paused).");
            return;
        }

        if (!liveAvailable) {
            dto.setThresholdCrossed(false);
            dto.setThresholdStatus("NO_LIVE_PRICE");
            dto.setThresholdMessage("Waiting for live Kafka stock price to evaluate thresholds.");
            return;
        }

        if (upperEnabled && gainOrLossPercent.compareTo(upperPercent) >= 0) {
            dto.setThresholdCrossed(true);
            dto.setThresholdStatus("UPPER_CROSSED");
            dto.setThresholdMessage(String.format(
                    "UPPER THRESHOLD CROSSED: %s reached %s (+%s%% vs buyPrice %s, limit +%s%% / target %s).",
                    dto.getTickerSymbol(), currentPrice, gainOrLossPercent, buyPrice, upperPercent, dto.getUpperTargetPrice()));
        } else if (lowerEnabled && gainOrLossPercent.compareTo(lowerPercent) <= 0) {
            dto.setThresholdCrossed(true);
            dto.setThresholdStatus("LOWER_CROSSED");
            dto.setThresholdMessage(String.format(
                    "LOWER THRESHOLD CROSSED: %s dropped to %s (%s%% vs buyPrice %s, limit %s%% / target %s).",
                    dto.getTickerSymbol(), currentPrice, gainOrLossPercent, buyPrice, lowerPercent, dto.getLowerTargetPrice()));
        } else {
            dto.setThresholdCrossed(false);
            dto.setThresholdStatus("WITHIN_THRESHOLD");
            dto.setThresholdMessage(String.format(
                    "%s is within threshold limits (current change %s%%).",
                    dto.getTickerSymbol(), gainOrLossPercent));
        }
    }

    private BigDecimal computeTargetPrice(BigDecimal buyPrice, BigDecimal percent) {
        BigDecimal multiplier = BigDecimal.ONE.add(percent.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return buyPrice.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal computePercent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO_AMOUNT;
        }
        return numerator.divide(denominator, 6, RoundingMode.HALF_UP)
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private String resolvePerformanceStatus(BigDecimal amount) {
        int cmp = amount.compareTo(ZERO_AMOUNT);
        if (cmp > 0) {
            return "GAIN";
        }
        if (cmp < 0) {
            return "LOSS";
        }
        return "NEUTRAL";
    }
}
