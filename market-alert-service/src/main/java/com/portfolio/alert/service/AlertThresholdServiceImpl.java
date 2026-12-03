package com.portfolio.alert.service;

import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.exception.DuplicateThresholdException;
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
import java.util.List;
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

    public AlertThresholdServiceImpl(AlertThresholdRepository thresholdRepository,
                                     ThresholdValidator thresholdValidator,
                                     ThresholdMapper thresholdMapper) {
        this.thresholdRepository = thresholdRepository;
        this.thresholdValidator = thresholdValidator;
        this.thresholdMapper = thresholdMapper;
    }

    @Override
    public ThresholdResponse setThreshold(CreateThresholdRequest request) {
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(request.getTickerSymbol());
        String userId = ThresholdHelper.normalizeUserId(request.getUserId());
        Long stockId = request.getStockId();

        logger.debug("Executing setThreshold: userId='{}', stockId={}, ticker='{}'",
                userId, stockId, normalizedTicker);

        ThresholdValidator.ResolvedPercentages resolved = thresholdValidator.resolveForCreate(
                request.getUpperThresholdPercent(),
                request.getLowerThresholdPercent()
        );

        if (thresholdRepository.existsByUserIdAndStockId(userId, stockId)) {
            logger.warn("SetThreshold rejected - duplicate configuration exists: userId='{}', stockId={}, ticker='{}'",
                    userId, stockId, normalizedTicker);
            throw new DuplicateThresholdException(
                    "Threshold already exists for user '" + userId + "' and stockId '" + stockId + "'. Use PUT API to update.");
        }

        AlertThreshold entity = thresholdMapper.toEntity(request, resolved.upper(), resolved.lower());
        AlertThreshold saved = thresholdRepository.save(entity);

        auditLogger.info("ACTION=CREATE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | upper={}% | lower={}% | thresholdId={}",
                userId, stockId, normalizedTicker, saved.getUpperThresholdPercent(), saved.getLowerThresholdPercent(), saved.getId());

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

        ThresholdValidator.ResolvedPercentages resolved = thresholdValidator.resolveForUpdate(
                request.getUpperThresholdPercent(),
                request.getLowerThresholdPercent(),
                existing.getUpperThresholdPercent(),
                existing.getLowerThresholdPercent()
        );

        BigDecimal oldUpper = existing.getUpperThresholdPercent();
        BigDecimal oldLower = existing.getLowerThresholdPercent();

        thresholdMapper.updateEntity(existing, resolved.upper(), resolved.lower());
        AlertThreshold updated = thresholdRepository.save(existing);

        auditLogger.info("ACTION=UPDATE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | oldUpper={}% | oldLower={}% | newUpper={}% | newLower={}% | thresholdId={}",
                normalizedUser, stockId, updated.getTickerSymbol(), oldUpper, oldLower,
                updated.getUpperThresholdPercent(), updated.getLowerThresholdPercent(), updated.getId());

        String msg = buildStatusMessage("updated", updated);
        return thresholdMapper.toResponse(updated, msg);
    }

    @Override
    @Transactional(readOnly = true)
    public UserThresholdsResponse getThresholdsByUser(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing getThresholdsByUser: userId='{}'", normalizedUser);

        List<AlertThreshold> list = thresholdRepository.findByUserId(normalizedUser);
        logger.debug("Found {} threshold records for userId='{}'", list.size(), normalizedUser);

        List<ThresholdResponse> responses = list.stream()
                .map(t -> thresholdMapper.toResponse(t, buildStatusMessage("retrieved", t)))
                .collect(Collectors.toList());

        String msg = responses.isEmpty()
                ? String.format("No thresholds found for user '%s'.", normalizedUser)
                : String.format("Retrieved %d threshold(s) for user '%s'.", responses.size(), normalizedUser);

        return new UserThresholdsResponse(msg, normalizedUser, responses.size(), responses);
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

        thresholdRepository.delete(existing);

        auditLogger.info("ACTION=DELETE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stockId={} | ticker='{}' | deletedThresholdId={}",
                normalizedUser, stockId, existing.getTickerSymbol(), existing.getId());

        String msg = String.format(
                "Threshold deleted successfully for user '%s' and ticker '%s' (stockId=%d).",
                normalizedUser, existing.getTickerSymbol(), stockId);

        return new DeleteThresholdResponse(
                msg,
                existing.getId(),
                normalizedUser,
                stockId,
                existing.getTickerSymbol(),
                LocalDateTime.now()
        );
    }

    private String buildStatusMessage(String action, AlertThreshold entity) {
        String upperStatus = entity.getUpperThresholdPercent().compareTo(BigDecimal.ZERO) > 0
                ? "+" + entity.getUpperThresholdPercent() + "% (alert enabled)"
                : "0.00% (not set - no alert)";
        String lowerStatus = entity.getLowerThresholdPercent().compareTo(BigDecimal.ZERO) < 0
                ? entity.getLowerThresholdPercent() + "% (alert enabled)"
                : "0.00% (not set - no alert)";

        return String.format(
                "Threshold %s successfully for ticker '%s' (stockId=%d): upper=%s, lower=%s.",
                action, entity.getTickerSymbol(), entity.getStockId(), upperStatus, lowerStatus);
    }
}
