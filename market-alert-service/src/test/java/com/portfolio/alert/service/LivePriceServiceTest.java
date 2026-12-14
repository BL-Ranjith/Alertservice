package com.portfolio.alert.service;

import com.portfolio.alert.client.ExternalStockPriceClient;
import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.client.PortfolioServiceClient.StockInfo;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.rabbitmq.AlertEventProducer;
import com.portfolio.alert.repository.AlertThresholdRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LivePriceServiceTest {

    @Mock
    private ExternalStockPriceClient externalStockPriceClient;
    @Mock
    private PortfolioServiceClient portfolioServiceClient;
    @Mock
    private AlertThresholdRepository alertThresholdRepository;
    @Mock
    private AlertEventProducer alertEventProducer;
    @Mock
    private AlertHistoryService alertHistoryService;

    private LivePriceServiceImpl livePriceService;

    @BeforeEach
    void setUp() {
        livePriceService = new LivePriceServiceImpl(
                externalStockPriceClient,
                portfolioServiceClient,
                alertThresholdRepository,
                alertEventProducer,
                alertHistoryService
        );
    }

    @Test
    @DisplayName("Record live price caches in memory, evaluates breaches via portfolio-service holdings, deduplicates, and publishes RabbitMQ email alerts")
    void recordLivePrice_EvaluatesAndTriggersRabbitMqAlerts() {
        StockInfo reliance = new StockInfo(1L, "RELIANCE", "Reliance Industries", "NSE", "Energy");
        HoldingInfo holding = new HoldingInfo(
                10L, 1L, "RELIANCE", "Reliance Industries", "NSE", "Energy", 5, new BigDecimal("100.00"));
        AlertThreshold threshold = new AlertThreshold(
                100L, "vimalesh@example.com", 1L, "RELIANCE",
                new BigDecimal("10.00"), new BigDecimal("-5.00"),
                LocalDateTime.now(), LocalDateTime.now());

        when(portfolioServiceClient.findStockByTickerIfAvailable("RELIANCE")).thenReturn(Optional.of(reliance));
        when(alertThresholdRepository.findByTickerSymbolIgnoreCase("RELIANCE")).thenReturn(List.of(threshold));
        when(portfolioServiceClient.getUserHoldings("vimalesh@example.com")).thenReturn(List.of(holding));
        when(alertEventProducer.publishThresholdAlert(any(ThresholdAlertEvent.class))).thenReturn(true);

        // 1) Upper breach triggers 1 RabbitMQ alert email event with live valuation and marks DB flag
        LivePriceResponse response = livePriceService.recordLivePrice(
                new StockPriceEvent("RELIANCE.NS", new BigDecimal("120.00"), null));

        assertEquals("RELIANCE", response.getTickerSymbol());
        assertEquals(1L, response.getStockId());
        assertEquals(new BigDecimal("120.00"), response.getCurrentPrice());
        assertTrue(livePriceService.getLatestPrice("RELIANCE").isPresent());
        assertTrue(threshold.isUpperAlertSent());
        assertFalse(threshold.isLowerAlertSent());

        ArgumentCaptor<ThresholdAlertEvent> eventCaptor = ArgumentCaptor.forClass(ThresholdAlertEvent.class);
        verify(alertEventProducer, times(1)).publishThresholdAlert(eventCaptor.capture());
        assertEquals(new BigDecimal("600.00"), eventCaptor.getValue().getCurrentValuation());
        verify(alertThresholdRepository, times(1)).save(threshold);
        verify(alertHistoryService, times(1)).recordTriggeredAlert(any(ThresholdAlertEvent.class), eq("TRIGGERED"));

        // 2) Fluctuating back inside then re-crossing upper threshold does NOT send a duplicate upper email
        livePriceService.recordLivePrice(new StockPriceEvent("RELIANCE", new BigDecimal("102.00"), null));
        livePriceService.recordLivePrice(new StockPriceEvent("RELIANCE", new BigDecimal("125.00"), null));
        verify(alertEventProducer, times(1)).publishThresholdAlert(any(ThresholdAlertEvent.class));

        // 3) Crossing lower threshold triggers 1 lower alert email event independently
        livePriceService.recordLivePrice(new StockPriceEvent("RELIANCE", new BigDecimal("90.00"), null));
        assertTrue(threshold.isLowerAlertSent());
        verify(alertEventProducer, times(2)).publishThresholdAlert(any(ThresholdAlertEvent.class));
        verify(alertThresholdRepository, times(2)).save(threshold);

        // 4) Subsequent ticks skip portfolio-service calls completely once both sides are already sent
        livePriceService.recordLivePrice(new StockPriceEvent("RELIANCE", new BigDecimal("80.00"), null));
        verify(alertEventProducer, times(2)).publishThresholdAlert(any(ThresholdAlertEvent.class));
    }

    @Test
    @DisplayName("Failed RabbitMQ publish does not mark threshold as alerted so next tick retries")
    void recordLivePrice_RabbitMqFailure_DoesNotMarkAlertSent() {
        StockInfo reliance = new StockInfo(1L, "RELIANCE", "Reliance Industries", "NSE", "Energy");
        HoldingInfo holding = new HoldingInfo(
                10L, 1L, "RELIANCE", "Reliance Industries", "NSE", "Energy", 5, new BigDecimal("100.00"));
        AlertThreshold threshold = new AlertThreshold(
                100L, "vimalesh@example.com", 1L, "RELIANCE",
                new BigDecimal("10.00"), new BigDecimal("-5.00"),
                LocalDateTime.now(), LocalDateTime.now());

        when(portfolioServiceClient.findStockByTickerIfAvailable("RELIANCE")).thenReturn(Optional.of(reliance));
        when(alertThresholdRepository.findByTickerSymbolIgnoreCase("RELIANCE")).thenReturn(List.of(threshold));
        when(portfolioServiceClient.getUserHoldings("vimalesh@example.com")).thenReturn(List.of(holding));
        when(alertEventProducer.publishThresholdAlert(any(ThresholdAlertEvent.class))).thenReturn(false);

        livePriceService.recordLivePrice(new StockPriceEvent("RELIANCE", new BigDecimal("120.00"), null));

        assertFalse(threshold.isUpperAlertSent());
        verify(alertThresholdRepository, never()).save(any());
    }

    @Test
    @DisplayName("Sync from external friend API updates live price cache")
    void syncFromExternalApi_UpdatesCache() {
        StockInfo tcs = new StockInfo(2L, "TCS", "TCS Ltd", "NSE", "IT");
        when(externalStockPriceClient.fetchLivePrices()).thenReturn(List.of(
                new StockPriceEvent("TCS", new BigDecimal("4100.00"), LocalDateTime.now())));
        when(portfolioServiceClient.findStockByTickerIfAvailable("TCS")).thenReturn(Optional.of(tcs));
        when(alertThresholdRepository.findByTickerSymbolIgnoreCase("TCS")).thenReturn(Collections.emptyList());

        List<LivePriceResponse> synced = livePriceService.syncFromExternalApi();
        assertEquals(1, synced.size());
        assertEquals("TCS", synced.get(0).getTickerSymbol());
        assertEquals(1, livePriceService.getAllLatestPrices().size());
        assertTrue(livePriceService.getLatestPrice("TCS").isPresent());
        assertTrue(livePriceService.getLatestPrice(null).isEmpty());
    }

    @Test
    @DisplayName("Record live price validates blank ticker and non-positive price")
    void recordLivePrice_InvalidInputsThrow() {
        assertThrows(InvalidThresholdException.class, () -> livePriceService.recordLivePrice(null));
        assertThrows(InvalidThresholdException.class, () ->
                livePriceService.recordLivePrice(new StockPriceEvent("  ", new BigDecimal("100.00"), null)));
        assertThrows(InvalidThresholdException.class, () ->
                livePriceService.recordLivePrice(new StockPriceEvent("TCS", BigDecimal.ZERO, null)));
        assertThrows(InvalidThresholdException.class, () ->
                livePriceService.recordLivePrice(new StockPriceEvent("TCS", null, null)));
    }
}
