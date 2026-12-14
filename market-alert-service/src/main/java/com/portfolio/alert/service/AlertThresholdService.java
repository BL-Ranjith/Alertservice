package com.portfolio.alert.service;

import com.portfolio.alert.dto.*;

import java.util.Map;

public interface AlertThresholdService {

    ThresholdResponse setThreshold(CreateThresholdRequest request);

    ThresholdResponse updateThreshold(String userId, Long stockId, UpdateThresholdRequest request);

    ThresholdResponse updateThresholdByTicker(String userId, String tickerSymbol, UpdateThresholdRequest request);

    UserThresholdsResponse getThresholdsByUser(String userId);

    ThresholdResponse getThresholdByUserAndStock(String userId, Long stockId);

    ThresholdResponse getThresholdByUserAndTicker(String userId, String tickerSymbol);

    DeleteThresholdResponse deleteThreshold(String userId, Long stockId);

    DeleteThresholdResponse deleteThresholdByTicker(String userId, String tickerSymbol);

    Map<String, Object> deleteAllThresholdsByUser(String userId);
}
