package com.portfolio.alert.controller;

import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.EventSeverity;
import com.portfolio.alert.entity.MarketEventCategory;
import com.portfolio.alert.entity.MarketEventStatus;
import com.portfolio.alert.service.MarketEventService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MarketEventController.class)
class MarketEventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MarketEventService marketEventService;

    @Test
    @DisplayName("GET /api/v1/market-events/users/{userId} returns dashboard summary, events, and preferences")
    void getDashboard_ReturnsOk() throws Exception {
        MarketEventResponse event = new MarketEventResponse();
        event.setId(10L);
        event.setTickerSymbol("RELIANCE");
        event.setCategory(MarketEventCategory.PRICE_MOVEMENT);
        event.setSeverity(EventSeverity.MEDIUM);
        event.setTitle("Unusual price movement");
        event.setDescription("Price moved up 0.46% against rolling baseline.");
        event.setStatus(MarketEventStatus.UNREAD);

        MarketEventDashboardResponse dashboard = new MarketEventDashboardResponse();
        dashboard.setUserId("user@example.com");
        dashboard.setSummary(new MarketEventSummaryDto(1, 1, 0, 1, 0, 0));
        dashboard.setEvents(List.of(event));
        dashboard.setPreferences(new MarketEventPreferenceResponse());
        dashboard.setTimestamp(LocalDateTime.now());

        when(marketEventService.getDashboard(eq("user@example.com"), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(dashboard);

        mockMvc.perform(get("/api/v1/market-events/users/user@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalEvents").value(1))
                .andExpect(jsonPath("$.events[0].tickerSymbol").value("RELIANCE"))
                .andExpect(jsonPath("$.events[0].severity").value("MEDIUM"));
    }

    @Test
    @DisplayName("PATCH read/acknowledge, PUT preferences, and POST ingest endpoints work cleanly")
    void eventActionsAndPreferences_ReturnOk() throws Exception {
        MarketEventResponse readEvent = new MarketEventResponse();
        readEvent.setId(10L);
        readEvent.setStatus(MarketEventStatus.READ);
        readEvent.setRead(true);

        when(marketEventService.markAsRead("user@example.com", 10L)).thenReturn(readEvent);
        mockMvc.perform(patch("/api/v1/market-events/users/user@example.com/10/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        MarketEventPreferenceResponse prefRes = new MarketEventPreferenceResponse();
        prefRes.setUserId("user@example.com");
        prefRes.setMinSeverity(EventSeverity.HIGH);
        prefRes.setEmailEnabled(true);

        when(marketEventService.updatePreferences(eq("user@example.com"), any(MarketEventPreferenceRequest.class)))
                .thenReturn(prefRes);
        mockMvc.perform(put("/api/v1/market-events/users/user@example.com/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minSeverity\":\"HIGH\",\"emailEnabled\":true,\"cooldownSeconds\":60}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minSeverity").value("HIGH"))
                .andExpect(jsonPath("$.emailEnabled").value(true));

        when(marketEventService.clearAllEvents("user@example.com"))
                .thenReturn(Map.of("userId", "user@example.com", "clearedCount", 1));
        mockMvc.perform(delete("/api/v1/market-events/users/user@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clearedCount").value(1));

        when(marketEventService.processMarketTick(any()))
                .thenReturn(new MarketTickIngestResponse(true, "PROCESSED_NO_SIGNAL", "RELIANCE", 0, List.of(), "ok", LocalDateTime.now()));
        mockMvc.perform(post("/api/v1/market-events/ingest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickerSymbol\":\"RELIANCE\",\"price\":1280.50,\"volume\":150000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true));
    }
}
