package com.portfolio.alert.service;

import com.portfolio.alert.dto.*;

public interface AlertThresholdService {

    ThresholdResponse setThreshold(CreateThresholdRequest request);

    ThresholdResponse updateThreshold(String userId, Long stockId, UpdateThresholdRequest request);

    UserThresholdsResponse getThresholdsByUser(String userId);

    ThresholdResponse getThresholdByUserAndStock(String userId, Long stockId);

    DeleteThresholdResponse deleteThreshold(String userId, Long stockId);
}
