package com.portfolio.alert.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response returned when ingesting or simulating a market tick through US12 detection.
 */
public class MarketTickIngestResponse {

    private boolean accepted;
    private String status;
    private String tickerSymbol;
    private int detectedCount;
    private List<MarketEventResponse> events;
    private String message;
    private LocalDateTime processedAt;

    public MarketTickIngestResponse() {
    }

    public MarketTickIngestResponse(boolean accepted, String status, String tickerSymbol,
                                    int detectedCount, List<MarketEventResponse> events,
                                    String message, LocalDateTime processedAt) {
        this.accepted = accepted;
        this.status = status;
        this.tickerSymbol = tickerSymbol;
        this.detectedCount = detectedCount;
        this.events = events;
        this.message = message;
        this.processedAt = processedAt;
    }

    public boolean isAccepted() {
        return accepted;
    }

    public void setAccepted(boolean accepted) {
        this.accepted = accepted;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTickerSymbol() {
        return tickerSymbol;
    }

    public void setTickerSymbol(String tickerSymbol) {
        this.tickerSymbol = tickerSymbol;
    }

    public int getDetectedCount() {
        return detectedCount;
    }

    public void setDetectedCount(int detectedCount) {
        this.detectedCount = detectedCount;
    }

    public List<MarketEventResponse> getEvents() {
        return events;
    }

    public void setEvents(List<MarketEventResponse> events) {
        this.events = events;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
