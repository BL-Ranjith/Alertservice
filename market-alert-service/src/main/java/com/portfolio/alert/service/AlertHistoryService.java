package com.portfolio.alert.service;

import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.dto.UpdateAlertHistoryRequest;
import com.portfolio.alert.dto.UserAlertHistoryResponse;

import java.util.Map;

public interface AlertHistoryService {

    AlertHistoryResponse recordTriggeredAlert(ThresholdAlertEvent event);

    UserAlertHistoryResponse getAlertHistoryByUser(String userId);

    UserAlertHistoryResponse getAlertHistoryByUserAndStock(String userId, Long stockId);

    AlertHistoryResponse updateAlertHistory(Long id, UpdateAlertHistoryRequest request);

    Map<String, Object> deleteAlertHistory(Long id);
}
