package com.portfolio.alert.service;

import com.portfolio.alert.dto.ThresholdAlertEvent;

/**
 * Sends threshold breach notification emails to users.
 */
public interface EmailNotificationService {

    void sendThresholdAlertEmail(ThresholdAlertEvent event);
}
