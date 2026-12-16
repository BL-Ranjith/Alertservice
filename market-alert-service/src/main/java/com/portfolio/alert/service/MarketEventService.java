package com.portfolio.alert.service;

import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.EventSeverity;
import com.portfolio.alert.entity.MarketEventCategory;
import com.portfolio.alert.entity.MarketEventStatus;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * Service interface for US12 Intelligent Market Event Detection and Predictive Alerts.
 */
public interface MarketEventService {

    MarketTickIngestResponse processMarketTick(StockPriceEvent event);

    MarketEventDashboardResponse getDashboard(
            String userId,
            MarketEventCategory category,
            EventSeverity severity,
            String ticker,
            MarketEventStatus status);

    MarketEventResponse getEventDetail(String userId, Long eventId);

    MarketEventResponse markAsRead(String userId, Long eventId);

    MarketEventResponse acknowledgeEvent(String userId, Long eventId);

    Map<String, Object> markAllAsRead(String userId);

    Map<String, Object> clearAllEvents(String userId);

    Map<String, Object> clearEventById(String userId, Long eventId);

    MarketEventPreferenceResponse getPreferences(String userId);

    MarketEventPreferenceResponse updatePreferences(String userId, MarketEventPreferenceRequest request);

    SseEmitter subscribe(String userId);

    List<MarketEventResponse> triggerDemoSignals(String userId);
}
