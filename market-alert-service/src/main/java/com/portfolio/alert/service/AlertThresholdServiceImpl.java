package com.portfolio.alert.service;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.dto.UpdateThresholdRequest;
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
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service implementation containing pure business workflow orchestration for US8.
 * Validation, Mapping, and Helper routines are isolated in dedicated components.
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
        String normalizedStock = ThresholdHelper.normalizeStockSymbol(request.getStockSymbol());
        String userId = ThresholdHelper.normalizeUserId(request.getUserId());

        logger.debug("Executing setThreshold: userId='{}', stock='{}'", userId, normalizedStock);

        // Delegated to dedicated validator
        thresholdValidator.validatePercentages(request.getUpperThresholdPercent(), request.getLowerThresholdPercent());

        if (thresholdRepository.existsByUserIdAndStockSymbol(userId, normalizedStock)) {
            logger.warn("SetThreshold rejected - duplicate configuration exists: userId='{}', stock='{}'",
                    userId, normalizedStock);
            throw new DuplicateThresholdException(
                    "Threshold configuration already exists for user '" + userId + "' and stock '" + normalizedStock + "'. Use update API to modify.");
        }

        // Delegated to dedicated mapper
        AlertThreshold entity = thresholdMapper.toEntity(request);
        AlertThreshold saved = thresholdRepository.save(entity);

        // Company Standard Audit Log entry (US8 requirement: log all user actions)
        auditLogger.info("ACTION=CREATE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stock='{}' | upper=+{}% | lower={}% | thresholdId={}",
                userId, normalizedStock, saved.getUpperThresholdPercent(), saved.getLowerThresholdPercent(), saved.getId());

        return thresholdMapper.toResponse(saved);
    }

    @Override
    public ThresholdResponse updateThreshold(String userId, String stockSymbol, UpdateThresholdRequest request) {
        String normalizedStock = ThresholdHelper.normalizeStockSymbol(stockSymbol);
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);

        logger.debug("Executing updateThreshold: userId='{}', stock='{}'", normalizedUser, normalizedStock);

        // Delegated to dedicated validator
        thresholdValidator.validatePercentages(request.getUpperThresholdPercent(), request.getLowerThresholdPercent());

        AlertThreshold existing = thresholdRepository.findByUserIdAndStockSymbol(normalizedUser, normalizedStock)
                .orElseThrow(() -> {
                    logger.warn("UpdateThreshold rejected - record not found: userId='{}', stock='{}'",
                            normalizedUser, normalizedStock);
                    return new ResourceNotFoundException("No threshold found for user '" + normalizedUser + "' and stock '" + normalizedStock + "'");
                });

        BigDecimal oldUpper = existing.getUpperThresholdPercent();
        BigDecimal oldLower = existing.getLowerThresholdPercent();

        // Delegated to dedicated mapper
        thresholdMapper.updateEntity(existing, request);
        AlertThreshold updated = thresholdRepository.save(existing);

        // Company Standard Audit Log entry (US8 requirement: log all user actions)
        auditLogger.info("ACTION=UPDATE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stock='{}' | oldUpper=+{}% | oldLower={}% | newUpper=+{}% | newLower={}% | thresholdId={}",
                normalizedUser, normalizedStock, oldUpper, oldLower, updated.getUpperThresholdPercent(), updated.getLowerThresholdPercent(), updated.getId());

        return thresholdMapper.toResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ThresholdResponse> getThresholdsByUser(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        logger.debug("Executing getThresholdsByUser: userId='{}'", normalizedUser);

        List<AlertThreshold> list = thresholdRepository.findByUserId(normalizedUser);
        logger.debug("Found {} threshold records for userId='{}'", list.size(), normalizedUser);

        return list.stream()
                .map(thresholdMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ThresholdResponse getThresholdByUserAndStock(String userId, String stockSymbol) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        String normalizedStock = ThresholdHelper.normalizeStockSymbol(stockSymbol);
        logger.debug("Executing getThresholdByUserAndStock: userId='{}', stock='{}'", normalizedUser, normalizedStock);

        AlertThreshold threshold = thresholdRepository.findByUserIdAndStockSymbol(normalizedUser, normalizedStock)
                .orElseThrow(() -> {
                    logger.warn("GetThreshold rejected - record not found: userId='{}', stock='{}'",
                            normalizedUser, normalizedStock);
                    return new ResourceNotFoundException(
                            "No threshold found for user '" + normalizedUser + "' and stock '" + normalizedStock + "'");
                });

        return thresholdMapper.toResponse(threshold);
    }

    @Override
    public void deleteThreshold(String userId, String stockSymbol) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        String normalizedStock = ThresholdHelper.normalizeStockSymbol(stockSymbol);

        logger.debug("Executing deleteThreshold: userId='{}', stock='{}'", normalizedUser, normalizedStock);

        AlertThreshold existing = thresholdRepository.findByUserIdAndStockSymbol(normalizedUser, normalizedStock)
                .orElseThrow(() -> {
                    logger.warn("DeleteThreshold rejected - record not found: userId='{}', stock='{}'",
                            normalizedUser, normalizedStock);
                    return new ResourceNotFoundException(
                            "No threshold found for user '" + normalizedUser + "' and stock '" + normalizedStock + "'");
                });

        thresholdRepository.delete(existing);

        // Company Standard Audit Log entry (US8 requirement: log all user actions)
        auditLogger.info("ACTION=DELETE_THRESHOLD | STATUS=SUCCESS | userId='{}' | stock='{}' | deletedThresholdId={}",
                normalizedUser, normalizedStock, existing.getId());
    }
}
