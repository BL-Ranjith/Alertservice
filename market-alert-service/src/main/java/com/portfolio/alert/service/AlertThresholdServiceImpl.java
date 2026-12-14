package com.portfolio.alert.service;

import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.DuplicateThresholdException;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.mapper.ThresholdMapper;
import com.portfolio.alert.repository.AlertThresholdRepository;
import com.portfolio.alert.util.ThresholdHelper;
import com.portfolio.alert.validator.ThresholdValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service implementation for US8 alert thresholds.
 * Unset thresholds default to 0.00 (no alert message will be sent for that side).
 */
@Service
@Transactional
public class AlertThresholdServiceImpl implements AlertThresholdService {

    private static final Logger logger = LoggerFactory.getLogger(AlertThresholdServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");

    private final AlertThresholdRepository thresholdRepository;
    private final ThresholdValidator thresholdValidator;
    private final ThresholdMapper thresholdMapper;
    private final PortfolioServiceClient portfolioServiceClient;

    public AlertThresholdServiceImpl(AlertThresholdRepository thresholdRepository,
                                     ThresholdValidator thresholdValidator,
                                     ThresholdMapper thresholdMapper,
                                     PortfolioServiceClient portfolioServiceClient) {
        this.thresholdRepository = thresholdRepository;
        this.thresholdValidator = thresholdValidator;
        this.thresholdMapper = thresholdMapper;
        this.portfolioServiceClient = portfolioServiceClient;
    }

    @Override
    public ThresholdResponse setThreshold(CreateThresholdRequest request) {
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(request.getTickerSymbol());
        String userId = ThresholdHelper.normalizeUserId(request.getUserId());

        logger.debug("Executing setThreshold: userId='{}', ticker='{}'", userId, normalizedTicker);

        ThresholdValidator.ResolvedPercentages resolved = thresholdValidator.resolveForCreate(
                request.getUpperThresholdPercent(),
                request.getLowerThresholdPercent()
        );

        if (thresholdRepository.existsByUserIdAndTickerSymbol(userId, normalizedTicker)) {
            logger.warn("SetThreshold rejected - duplicate configuration exists: userId='{}', ticker='{}'",
                    userId, normalizedTicker);
            throw new DuplicateThresholdException(
                    "Threshold already exists for user '" + userId + "' and ticker '" + normalizedTicker + "'. Use PUT API to update.");
        }

        PortfolioServiceClient.StockInfo stockInfo = portfolioServiceClient.resolveRequiredStockByTicker(normalizedTicker);
        Long stockId = stockInfo.id();
        String canonicalTicker = stockInfo.tickerSymbol();

        if (thresholdRepository.existsByUserIdAndStockId(userId, stockId)) {
            logger.warn("SetThreshold rejected - duplicate configuration exists: userId='{}', stockId={}, ticker='{}'",
                    userId, stockId, canonicalTicker);
            throw new DuplicateThresholdException(
                    "Threshold already exists for user '" + userId + "' and stockId '" + stockId + "'. Use PUT API to update.");
        }

        AlertThreshold entity = thresholdMapper.toEntity(
                request, stockId, canonicalTicker, resolved.upper(), resolved.lower());
        AlertThreshold saved = thresholdRepository.save(entity);

        auditLogger.info("ACTION=CREATE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | thresholdStatus={} | upper={}% | lower={}% | thresholdId={}",
                userId, stockId, canonicalTicker, saved.getStatus(),
                saved.getUpperThresholdPercent(), saved.getLowerThresholdPercent(), saved.getId());

        String msg = buildStatusMessage("created", saved);
        return thresholdMapper.toResponse(saved, msg);
    }

    @Override
    public ThresholdResponse updateThreshold(String userId, Long stockId, UpdateThresholdRequest request) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);

        logger.debug("Executing updateThreshold: userId='{}', stockId={}", normalizedUser, stockId);

        AlertThreshold existing = thresholdRepository.findByUserIdAndStockId(normalizedUser, stockId)
                .orElseThrow(() -> {
                    logger.warn("UpdateThreshold rejected - record not found: userId='{}', stockId={}",
                            normalizedUser, stockId);
                    return new ResourceNotFoundException("No threshold found for user '" + normalizedUser + "' and stockId '" + stockId + "'");
                });

        return applyUpdate(normalizedUser, existing, request);
    }

    @Override
    public ThresholdResponse updateThresholdByTicker(String userId, String tickerSymbol, UpdateThresholdRequest request) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing updateThresholdByTicker: userId='{}', ticker='{}'", normalizedUser, tickerSymbol);

        AlertThreshold existing = resolveExistingByTicker(normalizedUser, tickerSymbol);
        return applyUpdate(normalizedUser, existing, request);
    }

    private ThresholdResponse applyUpdate(String normalizedUser, AlertThreshold existing, UpdateThresholdRequest request) {
        if (request.getUpperThresholdPercent() == null
                && request.getLowerThresholdPercent() == null
                && request.getStatus() == null) {
            logger.warn("Validation failed: upperThresholdPercent, lowerThresholdPercent, and status are all null on update");
            throw new InvalidThresholdException(
                    "At least one of upperThresholdPercent, lowerThresholdPercent, or status must be provided.");
        }

        BigDecimal oldUpper = existing.getUpperThresholdPercent();
        BigDecimal oldLower = existing.getLowerThresholdPercent();
        ThresholdStatus oldStatus = existing.getStatus();

        if (request.getUpperThresholdPercent() != null || request.getLowerThresholdPercent() != null) {
            ThresholdValidator.ResolvedPercentages resolved = thresholdValidator.resolveForUpdate(
                    request.getUpperThresholdPercent(),
                    request.getLowerThresholdPercent(),
                    oldUpper,
                    oldLower
            );
            thresholdMapper.updateEntity(existing, resolved.upper(), resolved.lower());
            if (request.getUpperThresholdPercent() != null) {
                existing.setUpperAlertSent(false);
            }
            if (request.getLowerThresholdPercent() != null) {
                existing.setLowerAlertSent(false);
            }
        }

        if (request.getStatus() != null) {
            thresholdMapper.updateStatus(existing, request.getStatus());
        }

        AlertThreshold updated = thresholdRepository.save(existing);

        auditLogger.info("ACTION=UPDATE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | oldStatus={} | newStatus={} | oldUpper={}% | oldLower={}% | newUpper={}% | newLower={}% | thresholdId={}",
                normalizedUser, updated.getStockId(), updated.getTickerSymbol(), oldStatus, updated.getStatus(), oldUpper, oldLower,
                updated.getUpperThresholdPercent(), updated.getLowerThresholdPercent(), updated.getId());

        String msg = buildStatusMessage("updated", updated);
        return thresholdMapper.toResponse(updated, msg);
    }

    @Override
    @Transactional
    public UserThresholdsResponse getThresholdsByUser(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing getThresholdsByUser: userId='{}'", normalizedUser);

        List<AlertThreshold> list = thresholdRepository.findByUserId(normalizedUser);
        logger.debug("Found {} threshold records for userId='{}'", list.size(), normalizedUser);

        list = pruneOrphanThresholds(normalizedUser, list);

        List<ThresholdResponse> responses = list.stream()
                .map(t -> thresholdMapper.toResponse(t, buildStatusMessage("retrieved", t)))
                .collect(Collectors.toList());

        String msg = responses.isEmpty()
                ? String.format("No thresholds found for user '%s'.", normalizedUser)
                : String.format("Retrieved %d threshold(s) for user '%s'.", responses.size(), normalizedUser);

        return new UserThresholdsResponse(msg, normalizedUser, responses.size(), responses);
    }

    private List<AlertThreshold> pruneOrphanThresholds(String normalizedUser, List<AlertThreshold> thresholds) {
        if (thresholds == null || thresholds.isEmpty()) {
            return thresholds;
        }
        Optional<List<PortfolioServiceClient.HoldingInfo>> liveHoldingsOpt =
                portfolioServiceClient.fetchUserHoldingsIfReachable(normalizedUser);
        if (liveHoldingsOpt == null || liveHoldingsOpt.isEmpty()) {
            return thresholds;
        }

        List<PortfolioServiceClient.HoldingInfo> holdings = liveHoldingsOpt.get();
        Set<Long> activeStockIds = holdings.stream()
                .map(PortfolioServiceClient.HoldingInfo::stockId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Set<String> activeTickers = holdings.stream()
                .map(PortfolioServiceClient.HoldingInfo::tickerSymbol)
                .filter(t -> t != null && !t.isBlank())
                .map(t -> t.trim().toUpperCase())
                .collect(Collectors.toSet());

        List<AlertThreshold> remaining = new ArrayList<>();
        for (AlertThreshold threshold : thresholds) {
            boolean matchesStockId = threshold.getStockId() != null && activeStockIds.contains(threshold.getStockId());
            boolean matchesTicker = threshold.getTickerSymbol() != null
                    && activeTickers.contains(threshold.getTickerSymbol().trim().toUpperCase());
            if (matchesStockId || matchesTicker) {
                remaining.add(threshold);
            } else {
                thresholdRepository.delete(threshold);
                auditLogger.info("ACTION=PRUNE_ORPHAN_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | deletedThresholdId={}",
                        normalizedUser, threshold.getStockId(), threshold.getTickerSymbol(), threshold.getId());
            }
        }
        return remaining;
    }

    @Override
    @Transactional(readOnly = true)
    public ThresholdResponse getThresholdByUserAndStock(String userId, Long stockId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing getThresholdByUserAndStock: userId='{}', stockId={}", normalizedUser, stockId);

        AlertThreshold threshold = thresholdRepository.findByUserIdAndStockId(normalizedUser, stockId)
                .orElseThrow(() -> {
                    logger.warn("GetThreshold rejected - record not found: userId='{}', stockId={}",
                            normalizedUser, stockId);
                    return new ResourceNotFoundException(
                            "No threshold found for user '" + normalizedUser + "' and stockId '" + stockId + "'");
                });

        return thresholdMapper.toResponse(threshold, buildStatusMessage("retrieved", threshold));
    }

    @Override
    @Transactional(readOnly = true)
    public ThresholdResponse getThresholdByUserAndTicker(String userId, String tickerSymbol) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing getThresholdByUserAndTicker: userId='{}', ticker='{}'", normalizedUser, tickerSymbol);

        AlertThreshold threshold = resolveExistingByTicker(normalizedUser, tickerSymbol);
        return thresholdMapper.toResponse(threshold, buildStatusMessage("retrieved", threshold));
    }

    @Override
    public DeleteThresholdResponse deleteThreshold(String userId, Long stockId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);

        logger.debug("Executing deleteThreshold: userId='{}', stockId={}", normalizedUser, stockId);

        AlertThreshold existing = thresholdRepository.findByUserIdAndStockId(normalizedUser, stockId)
                .orElseThrow(() -> {
                    logger.warn("DeleteThreshold rejected - record not found: userId='{}', stockId={}",
                            normalizedUser, stockId);
                    return new ResourceNotFoundException(
                            "No threshold found for user '" + normalizedUser + "' and stockId '" + stockId + "'");
                });

        return performDelete(normalizedUser, existing);
    }

    @Override
    public DeleteThresholdResponse deleteThresholdByTicker(String userId, String tickerSymbol) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing deleteThresholdByTicker: userId='{}', ticker='{}'", normalizedUser, tickerSymbol);

        AlertThreshold existing = resolveExistingByTicker(normalizedUser, tickerSymbol);
        return performDelete(normalizedUser, existing);
    }

    @Override
    public Map<String, Object> deleteAllThresholdsByUser(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing deleteAllThresholdsByUser: userId='{}'", normalizedUser);

        List<AlertThreshold> existing = thresholdRepository.findByUserId(normalizedUser);
        int deletedCount = existing.size();
        if (deletedCount > 0) {
            thresholdRepository.deleteByUserId(normalizedUser);
        }

        auditLogger.info("ACTION=DELETE_ALL_THRESHOLDS | STATUS=SUCCESS | userId='{}' | deletedCount={}",
                normalizedUser, deletedCount);

        return Map.of(
                "message", "Deleted " + deletedCount + " threshold(s) for user '" + normalizedUser + "'.",
                "userId", normalizedUser,
                "deletedCount", deletedCount,
                "timestamp", LocalDateTime.now()
        );
    }

    private DeleteThresholdResponse performDelete(String normalizedUser, AlertThreshold existing) {
        thresholdRepository.delete(existing);

        auditLogger.info("ACTION=DELETE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | deletedThresholdId={}",
                normalizedUser, existing.getStockId(), existing.getTickerSymbol(), existing.getId());

        String msg = String.format(
                "Threshold deleted successfully for user '%s' and ticker '%s' (stockId=%d).",
                normalizedUser, existing.getTickerSymbol(), existing.getStockId());

        return new DeleteThresholdResponse(
                msg,
                existing.getId(),
                normalizedUser,
                existing.getStockId(),
                existing.getTickerSymbol(),
                LocalDateTime.now()
        );
    }

    private AlertThreshold resolveExistingByTicker(String normalizedUser, String tickerSymbol) {
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(tickerSymbol);
        return thresholdRepository.findByUserIdAndTickerSymbol(normalizedUser, normalizedTicker)
                .orElseGet(() -> {
                    PortfolioServiceClient.StockInfo stockInfo =
                            portfolioServiceClient.resolveRequiredStockByTicker(normalizedTicker);
                    return thresholdRepository.findByUserIdAndStockId(normalizedUser, stockInfo.id())
                            .orElseThrow(() -> {
                                logger.warn("Threshold record not found: userId='{}', ticker='{}' (stockId={})",
                                        normalizedUser, normalizedTicker, stockInfo.id());
                                return new ResourceNotFoundException(
                                        "No threshold found for user '" + normalizedUser + "' and ticker '" + normalizedTicker + "'");
                            });
                });
    }

    private String buildStatusMessage(String action, AlertThreshold entity) {
        ThresholdStatus effectiveStatus = entity.getStatus() != null
                ? entity.getStatus()
                : ThresholdStatus.ACTIVE;
        boolean isActive = effectiveStatus == ThresholdStatus.ACTIVE;

        String upperStatus = entity.getUpperThresholdPercent().compareTo(BigDecimal.ZERO) > 0
                ? "+" + entity.getUpperThresholdPercent() + (isActive ? "% (alert enabled)" : "% (paused - status INACTIVE)")
                : "0.00% (not set - no alert)";
        String lowerStatus = entity.getLowerThresholdPercent().compareTo(BigDecimal.ZERO) < 0
                ? entity.getLowerThresholdPercent() + (isActive ? "% (alert enabled)" : "% (paused - status INACTIVE)")
                : "0.00% (not set - no alert)";

        return String.format(
                "Threshold %s successfully for ticker '%s' (stockId=%d, status=%s): upper=%s, lower=%s.",
                action, entity.getTickerSymbol(), entity.getStockId(), effectiveStatus, upperStatus, lowerStatus);
    }
}
