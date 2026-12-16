package com.portfolio.alert.service;

import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.entity.MarketEvent;

/**
 * Sends threshold breach and US12 market event notification emails to users.
 */
public interface EmailNotificationService {

    void sendThresholdAlertEmail(ThresholdAlertEvent event);

    default boolean sendMarketEventEmail(MarketEvent event) {
        return false;
    }
}
