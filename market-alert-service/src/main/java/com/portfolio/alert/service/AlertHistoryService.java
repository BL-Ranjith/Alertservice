package com.portfolio.alert.service;

import com.portfolio.alert.dto.AlertHistoryResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.dto.UserAlertHistoryResponse;
import com.portfolio.alert.entity.AlertType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

public interface AlertHistoryService {

    AlertHistoryResponse recordTriggeredAlert(ThresholdAlertEvent event);

    default AlertHistoryResponse recordTriggeredAlert(ThresholdAlertEvent event, String status) {
        return recordTriggeredAlert(event);
    }

    default void markEmailFailed(ThresholdAlertEvent event) {
    }

    UserAlertHistoryResponse getAlertHistoryByUser(String userId);

    SseEmitter subscribe(String userId);

    Map<String, Object> clearAlertHistory(String userId);

    Map<String, Object> deleteAlertHistoryByTicker(String userId, String tickerSymbol, AlertType alertType);

    Map<String, Object> clearAlertHistoryById(String userId, Long historyId);
}
