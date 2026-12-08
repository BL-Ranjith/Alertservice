package com.portfolio.alert.service;

import com.portfolio.alert.client.PortfolioServiceClient;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.PortfolioSummaryDto;
import com.portfolio.alert.dto.StockValuationDto;
import com.portfolio.alert.entity.AlertThreshold;
import com.portfolio.alert.entity.ThresholdStatus;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.repository.AlertThresholdRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PortfolioValuationServiceTest {

    @Mock
    private PortfolioServiceClient portfolioServiceClient;
    @Mock
    private AlertThresholdRepository alertThresholdRepository;
    @Mock
    private LivePriceService livePriceService;

    private PortfolioValuationServiceImpl valuationService;

    @BeforeEach
    void setUp() {
        valuationService = new PortfolioValuationServiceImpl(
                portfolioServiceClient, alertThresholdRepository, livePriceService);
    }

    @Test
    @DisplayName("US9: Compute per-stock and overall portfolio valuation using Stream APIs with threshold checks")
    void getPortfolioSummary_ComputesAllMetricsAndThresholdFlags() {
        HoldingInfo h1 = new HoldingInfo(1L, 1L, "RELIANCE", "Reliance Industries Ltd", "NSE", "Energy",
                10, new BigDecimal("100.00"));
        HoldingInfo h2 = new HoldingInfo(2L, 2L, "TCS", "Tata Consultancy Services", "NSE", "IT",
                5, new BigDecimal("200.00"));
        HoldingInfo h3 = new HoldingInfo(3L, 3L, "INFY", "Infosys Ltd", "NSE", "IT",
                2, new BigDecimal("100.00"));

        AlertThreshold t1 = new AlertThreshold(10L, "u1@example.com", 1L, "RELIANCE",
                new BigDecimal("10.00"), new BigDecimal("0.00"), LocalDateTime.now(), LocalDateTime.now());
        AlertThreshold t2 = new AlertThreshold(11L, "u1@example.com", 2L, "TCS",
                new BigDecimal("10.00"), new BigDecimal("-5.00"), LocalDateTime.now(), LocalDateTime.now());

        when(portfolioServiceClient.getUserHoldings("u1@example.com")).thenReturn(List.of(h1, h2, h3));
        when(alertThresholdRepository.findByUserId("u1@example.com")).thenReturn(List.of(t1, t2));
        when(livePriceService.getLatestPrice("RELIANCE")).thenReturn(Optional.of(
                new LivePriceResponse("ok", "RELIANCE", 1L, new BigDecimal("120.00"), LocalDateTime.now(), LocalDateTime.now())));
        when(livePriceService.getLatestPrice("TCS")).thenReturn(Optional.of(
                new LivePriceResponse("ok", "TCS", 2L, new BigDecimal("180.00"), LocalDateTime.now(), LocalDateTime.now())));
        when(livePriceService.getLatestPrice("INFY")).thenReturn(Optional.empty());

        PortfolioSummaryDto summary = valuationService.getPortfolioSummary(" u1@example.com ");

        assertEquals("u1@example.com", summary.getUserId());
        assertEquals(3, summary.getTotalStocksCount());
        assertEquals(17, summary.getTotalQuantity());
        assertEquals(new BigDecimal("2200.00"), summary.getTotalInvestedAmount());
        assertEquals(new BigDecimal("2300.00"), summary.getOverallCurrentValuation());
        assertEquals(new BigDecimal("100.00"), summary.getOverallGainOrLossAmount());
        assertEquals(new BigDecimal("4.55"), summary.getOverallGainOrLossPercent());
        assertEquals("GAIN", summary.getOverallPerformanceStatus());
        assertEquals(2L, summary.getThresholdsCrossedCount());

        StockValuationDto relDto = summary.getStocks().get(0);
        assertEquals(1L, relDto.getHoldingId());
        assertTrue(relDto.isLivePriceAvailable());
        assertEquals("KAFKA_LIVE", relDto.getPriceSource());
        assertEquals(new BigDecimal("20.00"), relDto.getGainOrLossPercent());
        assertEquals(new BigDecimal("110.00"), relDto.getUpperTargetPrice());
        assertTrue(relDto.isThresholdCrossed());
        assertEquals("UPPER_CROSSED", relDto.getThresholdStatus());

        StockValuationDto tcsDto = summary.getStocks().get(1);
        assertEquals("LOSS", tcsDto.getPerformanceStatus());
        assertEquals(new BigDecimal("-10.00"), tcsDto.getGainOrLossPercent());
        assertEquals(new BigDecimal("190.00"), tcsDto.getLowerTargetPrice());
        assertTrue(tcsDto.isThresholdCrossed());
        assertEquals("LOWER_CROSSED", tcsDto.getThresholdStatus());

        StockValuationDto infyDto = summary.getStocks().get(2);
        assertFalse(infyDto.isLivePriceAvailable());
        assertEquals("BUY_PRICE_FALLBACK", infyDto.getPriceSource());
        assertEquals("NEUTRAL", infyDto.getPerformanceStatus());
        assertEquals("NOT_CONFIGURED", infyDto.getThresholdStatus());
    }

    @Test
    @DisplayName("US9: Portfolio summary for user with no holdings returns zeroed summary")
    void getPortfolioSummary_EmptyHoldings() {
        when(portfolioServiceClient.getUserHoldings("empty@example.com")).thenReturn(Collections.emptyList());
        when(alertThresholdRepository.findByUserId("empty@example.com")).thenReturn(Collections.emptyList());

        PortfolioSummaryDto summary = valuationService.getPortfolioSummary("empty@example.com");

        assertEquals(0, summary.getTotalStocksCount());
        assertEquals(new BigDecimal("0.00"), summary.getOverallCurrentValuation());
        assertEquals("NEUTRAL", summary.getOverallPerformanceStatus());
        assertTrue(summary.getMessage().contains("No holdings found"));
    }

    @Test
    @DisplayName("US9: Single stock valuation handles WITHIN_THRESHOLD, NO_LIVE_PRICE, and 404")
    void getStockValuation_WithinThresholdAndNotFound() {
        HoldingInfo h1 = new HoldingInfo(1L, 1L, "RELIANCE", "Reliance Industries Ltd", "NSE", "Energy",
                10, new BigDecimal("100.00"));
        AlertThreshold t1 = new AlertThreshold(10L, "u1@example.com", 1L, "RELIANCE",
                new BigDecimal("10.00"), new BigDecimal("-10.00"), LocalDateTime.now(), LocalDateTime.now());

        when(portfolioServiceClient.getUserHoldings("u1@example.com")).thenReturn(List.of(h1));
        when(alertThresholdRepository.findByUserIdAndStockId("u1@example.com", 1L)).thenReturn(Optional.of(t1));
        when(livePriceService.getLatestPrice("RELIANCE")).thenReturn(Optional.of(
                new LivePriceResponse("ok", "RELIANCE", 1L, new BigDecimal("105.00"), LocalDateTime.now(), LocalDateTime.now())));

        StockValuationDto dto = valuationService.getStockValuation("u1@example.com", 1L);
        assertFalse(dto.isThresholdCrossed());
        assertEquals("WITHIN_THRESHOLD", dto.getThresholdStatus());
        assertEquals(new BigDecimal("5.00"), dto.getGainOrLossPercent());

        when(livePriceService.getLatestPrice("RELIANCE")).thenReturn(Optional.empty());
        StockValuationDto waitingDto = valuationService.getStockValuation("u1@example.com", 1L);
        assertEquals("NO_LIVE_PRICE", waitingDto.getThresholdStatus());

        t1.setStatus(ThresholdStatus.INACTIVE);
        StockValuationDto inactiveDto = valuationService.getStockValuation("u1@example.com", 1L);
        assertFalse(inactiveDto.isThresholdCrossed());
        assertEquals("INACTIVE", inactiveDto.getThresholdStatus());

        assertThrows(ResourceNotFoundException.class,
                () -> valuationService.getStockValuation("u1@example.com", 99L));
    }
}
