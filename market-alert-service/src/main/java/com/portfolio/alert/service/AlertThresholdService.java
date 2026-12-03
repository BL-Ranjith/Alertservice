package com.portfolio.alert.service;

import com.portfolio.alert.dto.CreateThresholdRequest;
import com.portfolio.alert.dto.ThresholdResponse;
import com.portfolio.alert.dto.UpdateThresholdRequest;

import java.util.List;

public interface AlertThresholdService {

    ThresholdResponse setThreshold(CreateThresholdRequest request);

    ThresholdResponse updateThreshold(String userId, String stockSymbol, UpdateThresholdRequest request);

    List<ThresholdResponse> getThresholdsByUser(String userId);

    ThresholdResponse getThresholdByUserAndStock(String userId, String stockSymbol);

    void deleteThreshold(String userId, String stockSymbol);
}
