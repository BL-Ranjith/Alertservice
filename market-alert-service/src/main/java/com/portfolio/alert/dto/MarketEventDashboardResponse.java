package com.portfolio.alert.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Full Market Events dashboard payload returned to the US12 UI.
 */
public class MarketEventDashboardResponse {

    private String userId;
    private MarketEventSummaryDto summary;
    private List<MarketEventResponse> events;
    private MarketEventPreferenceResponse preferences;
    private String disclaimer;
    private LocalDateTime timestamp;

    public MarketEventDashboardResponse() {
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public MarketEventSummaryDto getSummary() {
        return summary;
    }

    public void setSummary(MarketEventSummaryDto summary) {
        this.summary = summary;
    }

    public List<MarketEventResponse> getEvents() {
        return events;
    }

    public void setEvents(List<MarketEventResponse> events) {
        this.events = events;
    }

    public MarketEventPreferenceResponse getPreferences() {
        return preferences;
    }

    public void setPreferences(MarketEventPreferenceResponse preferences) {
        this.preferences = preferences;
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
