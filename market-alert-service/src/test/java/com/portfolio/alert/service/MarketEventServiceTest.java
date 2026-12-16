package com.portfolio.alert.service;

import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.client.PortfolioServiceClient.StockInfo;
import com.portfolio.alert.config.MarketEventDetectionProperties;
import com.portfolio.alert.dto.*;
import com.portfolio.alert.entity.*;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertThresholdRepository;
import com.portfolio.alert.repository.MarketEventPreferenceRepository;
import com.portfolio.alert.repository.MarketEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketEventServiceTest {

    @Mock
    private MarketEventRepository marketEventRepository;
    @Mock
    private MarketEventPreferenceRepository preferenceRepository;
    @Mock
    private AlertThresholdRepository alertThresholdRepository;
    @Mock
    private PortfolioServiceClient portfolioServiceClient;
    @Mock
    private EmailNotificationService emailNotificationService;

    private MarketEventDetectionProperties props;
    private MarketEventServiceImpl service;

    @BeforeEach
    void setUp() {
        props = new MarketEventDetectionProperties();
        service = new MarketEventServiceImpl(
                marketEventRepository,
                preferenceRepository,
                alertThresholdRepository,
                portfolioServiceClient,
                emailNotificationService,
                props
        );

        AtomicLong idGen = new AtomicLong(1L);
        lenient().when(marketEventRepository.save(any(MarketEvent.class))).thenAnswer(inv -> {
            MarketEvent e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(idGen.getAndIncrement());
            }
            return e;
        });
        lenient().when(preferenceRepository.findDistinctUserIds()).thenReturn(List.of("user@example.com"));
        lenient().when(alertThresholdRepository.findDistinctUserIds()).thenReturn(List.of());
        lenient().when(portfolioServiceClient.fetchUserHoldingsIfReachable("user@example.com"))
                .thenReturn(Optional.of(List.of(
                        new HoldingInfo(11L, 1L, "RELIANCE", "Reliance Industries", "NSE", "Energy",
                                10, new BigDecimal("1000.00"))
                )));
        lenient().when(portfolioServiceClient.findStockByTickerIfAvailable("RELIANCE"))
                .thenReturn(Optional.of(new StockInfo(1L, "RELIANCE", "Reliance Industries", "NSE", "Energy")));
        lenient().when(preferenceRepository.findByUserId("user@example.com")).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Detects unusual price surge, volume spike, and elevated volatility vs rolling baselines")
    void processMarketTick_DetectsPriceVolumeAndVolatilitySignals() {
        LocalDateTime t0 = LocalDateTime.now().minusSeconds(50);

        // Baseline ticks (no anomalies)
        assertEquals("PROCESSED_NO_SIGNAL",
                service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("1000.00"), 100_000L, t0)).getStatus());
        assertEquals("PROCESSED_NO_SIGNAL",
                service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("1001.00"), 102_000L, t0.plusSeconds(10))).getStatus());
        assertEquals("PROCESSED_NO_SIGNAL",
                service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("999.00"), 98_000L, t0.plusSeconds(20))).getStatus());

        // Spike tick: +2.0% price surge (HIGH), 2.4x volume spike (HIGH), elevated volatility (HIGH/MEDIUM)
        MarketTickIngestResponse res = service.processMarketTick(
                new StockPriceEvent("RELIANCE", new BigDecimal("1020.00"), 240_000L, t0.plusSeconds(30)));

        assertTrue(res.isAccepted());
        assertEquals("DETECTED", res.getStatus());
        assertTrue(res.getDetectedCount() >= 2);
        assertTrue(res.getEvents().stream().anyMatch(e -> e.getEventType() == MarketEventType.PRICE_SURGE
                && e.getSeverity() == EventSeverity.HIGH
                && e.isPortfolioLinked()
                && Long.valueOf(11L).equals(e.getHoldingId())));
        assertTrue(res.getEvents().stream().anyMatch(e -> e.getEventType() == MarketEventType.VOLUME_SPIKE
                && e.getSeverity() == EventSeverity.HIGH));
    }

    @Test
    @DisplayName("Suppresses duplicate notifications for same event type within cooldown period")
    void processMarketTick_SuppressesDuplicatesWithinCooldown() {
        LocalDateTime t0 = LocalDateTime.now().minusSeconds(40);
        service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("1000.00"), 100_000L, t0));
        service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("1000.00"), 100_000L, t0.plusSeconds(5)));

        MarketTickIngestResponse first = service.processMarketTick(
                new StockPriceEvent("RELIANCE", new BigDecimal("1010.00"), 100_000L, t0.plusSeconds(10)));
        assertEquals(1, first.getDetectedCount());

        // Second price surge 5 seconds later should be suppressed by default 60s cooldown
        MarketTickIngestResponse duplicate = service.processMarketTick(
                new StockPriceEvent("RELIANCE", new BigDecimal("1015.00"), 100_000L, t0.plusSeconds(15)));
        assertEquals(0, duplicate.getDetectedCount());
        verify(marketEventRepository, times(1)).save(any(MarketEvent.class));
    }

    @Test
    @DisplayName("Applies user preferences for category, minimum severity, and optional email notifications")
    void processMarketTick_RespectsUserPreferencesAndSendsEmailWhenEnabled() {
        MarketEventPreference pref = new MarketEventPreference("user@example.com");
        pref.setPriceMovementEnabled(true);
        pref.setVolumeSpikeEnabled(false);
        pref.setVolatilityEnabled(false);
        pref.setMinSeverity(EventSeverity.HIGH);
        pref.setEmailEnabled(true);
        pref.setCooldownSeconds(60);

        when(preferenceRepository.findByUserId("user@example.com")).thenReturn(Optional.of(pref));
        when(emailNotificationService.sendMarketEventEmail(any(MarketEvent.class))).thenReturn(true);

        LocalDateTime t0 = LocalDateTime.now().minusSeconds(30);
        service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("1000.00"), 100_000L, t0));
        service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("1000.00"), 100_000L, t0.plusSeconds(5)));

        // +0.5% is MEDIUM -> filtered out because minSeverity is HIGH
        MarketTickIngestResponse mediumRes = service.processMarketTick(
                new StockPriceEvent("RELIANCE", new BigDecimal("1005.00"), 300_000L, t0.plusSeconds(10)));
        assertEquals(0, mediumRes.getDetectedCount());
        verify(emailNotificationService, never()).sendMarketEventEmail(any());

        // +2.0% is HIGH -> accepted & emailed; volume spike disabled -> ignored
        MarketTickIngestResponse highRes = service.processMarketTick(
                new StockPriceEvent("RELIANCE", new BigDecimal("1022.00"), 300_000L, t0.plusSeconds(15)));
        assertEquals(1, highRes.getDetectedCount());
        assertEquals(MarketEventCategory.PRICE_MOVEMENT, highRes.getEvents().get(0).getCategory());
        assertTrue(highRes.getEvents().get(0).isEmailSent());
        verify(emailNotificationService, times(1)).sendMarketEventEmail(any(MarketEvent.class));
    }

    @Test
    @DisplayName("Rejects invalid, stale/delayed, negative volume, and out-of-order market ticks")
    void processMarketTick_HandlesInvalidStaleAndOutOfOrderData() {
        assertFalse(service.processMarketTick(null).isAccepted());
        assertFalse(service.processMarketTick(new StockPriceEvent(" ", new BigDecimal("100"), null)).isAccepted());
        assertFalse(service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("-5"), null)).isAccepted());
        assertFalse(service.processMarketTick(new StockPriceEvent("RELIANCE", new BigDecimal("100"), -10L, null)).isAccepted());
        assertFalse(service.processMarketTick(
                new StockPriceEvent("RELIANCE", new BigDecimal("100"), LocalDateTime.now().minusHours(5))).isAccepted());

        LocalDateTime newer = LocalDateTime.now().minusSeconds(5);
        LocalDateTime older = newer.minusSeconds(20);
        assertTrue(service.processMarketTick(new StockPriceEvent("TCS", new BigDecimal("3500"), newer)).isAccepted());
        MarketTickIngestResponse outOfOrder = service.processMarketTick(new StockPriceEvent("TCS", new BigDecimal("3400"), older));
        assertFalse(outOfOrder.isAccepted());
        assertEquals("REJECTED_OUT_OF_ORDER", outOfOrder.getStatus());
    }

    @Test
    @DisplayName("Supports dashboard filtering, read/acknowledge transitions, clear, and preferences update")
    void dashboardFiltersAndLifecycleActions_Success() {
        MarketEvent e1 = new MarketEvent();
        e1.setId(1L);
        e1.setEventKey("k1");
        e1.setUserId("user@example.com");
        e1.setTickerSymbol("RELIANCE");
        e1.setCategory(MarketEventCategory.PRICE_MOVEMENT);
        e1.setEventType(MarketEventType.PRICE_SURGE);
        e1.setSeverity(EventSeverity.HIGH);
        e1.setTitle("Unusual price movement");
        e1.setDescription("Price moved up 2.10%");
        e1.setStatus(MarketEventStatus.UNREAD);
        e1.setDetectedAt(LocalDateTime.now());

        MarketEvent e2 = new MarketEvent();
        e2.setId(2L);
        e2.setEventKey("k2");
        e2.setUserId("user@example.com");
        e2.setTickerSymbol("TCS");
        e2.setCategory(MarketEventCategory.VOLUME_SPIKE);
        e2.setEventType(MarketEventType.VOLUME_SPIKE);
        e2.setSeverity(EventSeverity.MEDIUM);
        e2.setTitle("Volume spike");
        e2.setDescription("Volume is 2.0x baseline");
        e2.setStatus(MarketEventStatus.READ);
        e2.setDetectedAt(LocalDateTime.now().minusMinutes(1));

        when(marketEventRepository.findByUserIdAndIsClearedFalseOrderByDetectedAtDesc("user@example.com"))
                .thenReturn(List.of(e1, e2));

        MarketEventDashboardResponse filtered = service.getDashboard(
                "user@example.com", MarketEventCategory.PRICE_MOVEMENT, EventSeverity.HIGH, "reliance", MarketEventStatus.UNREAD);
        assertEquals(2, filtered.getSummary().getTotalEvents());
        assertEquals(1, filtered.getSummary().getUnreadCount());
        assertEquals(1, filtered.getEvents().size());

        when(marketEventRepository.findByIdAndUserIdAndIsClearedFalse(1L, "user@example.com")).thenReturn(Optional.of(e1));
        MarketEventResponse readRes = service.markAsRead("user@example.com", 1L);
        assertTrue(readRes.isRead());
        assertEquals(MarketEventStatus.READ, readRes.getStatus());

        MarketEventResponse ackRes = service.acknowledgeEvent("user@example.com", 1L);
        assertTrue(ackRes.isAcknowledged());
        assertEquals(MarketEventStatus.ACKNOWLEDGED, ackRes.getStatus());

        when(marketEventRepository.markClearedByIdAndUserId(99L, "user@example.com", MarketEventStatus.CLEARED)).thenReturn(0);
        assertThrows(ResourceNotFoundException.class, () -> service.clearEventById("user@example.com", 99L));

        when(preferenceRepository.save(any(MarketEventPreference.class))).thenAnswer(inv -> inv.getArgument(0));
        MarketEventPreferenceRequest prefReq = new MarketEventPreferenceRequest();
        prefReq.setEmailEnabled(true);
        prefReq.setMinSeverity(EventSeverity.HIGH);
        prefReq.setCooldownSeconds(120);
        MarketEventPreferenceResponse updatedPref = service.updatePreferences("user@example.com", prefReq);
        assertTrue(updatedPref.isEmailEnabled());
        assertEquals(EventSeverity.HIGH, updatedPref.getMinSeverity());
        assertEquals(120, updatedPref.getCooldownSeconds());
    }
}
