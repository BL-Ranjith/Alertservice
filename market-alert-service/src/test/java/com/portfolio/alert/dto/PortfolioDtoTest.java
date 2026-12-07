package com.portfolio.alert.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioDtoTest {

    @Test
    @DisplayName("US9 DTOs getters/setters work cleanly")
    void testUs9Dtos() {
        LocalDateTime now = LocalDateTime.now();

        StockPriceEvent event = new StockPriceEvent();
        event.setTickerSymbol("TCS");
        event.setPrice(new BigDecimal("3800.00"));
        event.setTimestamp(now);
        assertEquals("TCS", event.getTickerSymbol());
        assertEquals(new BigDecimal("3800.00"), event.getPrice());
        assertEquals(now, event.getTimestamp());

        LivePriceResponse lpr = new LivePriceResponse();
        lpr.setMessage("ok");
        lpr.setTickerSymbol("TCS");
        lpr.setStockId(2L);
        lpr.setCurrentPrice(new BigDecimal("3800.00"));
        lpr.setEventTimestamp(now);
        lpr.setUpdatedAt(now);
        assertEquals("ok", lpr.getMessage());
        assertEquals(now, lpr.getUpdatedAt());

        ThresholdAlertEvent alertEvent = new ThresholdAlertEvent();
        alertEvent.setEventId("e1");
        alertEvent.setUserId("u@example.com");
        alertEvent.setRecipientEmail("u@example.com");
        alertEvent.setStockId(2L);
        alertEvent.setTickerSymbol("TCS");
        alertEvent.setCompanyName("TCS Ltd");
        alertEvent.setQuantity(10);
        alertEvent.setBuyPrice(new BigDecimal("3500.00"));
        alertEvent.setCurrentPrice(new BigDecimal("3900.00"));
        alertEvent.setGainOrLossAmount(new BigDecimal("4000.00"));
        alertEvent.setGainOrLossPercent(new BigDecimal("11.43"));
        alertEvent.setBreachType("UPPER_CROSSED");
        alertEvent.setThresholdLimitPercent(new BigDecimal("10.00"));
        alertEvent.setTargetPrice(new BigDecimal("3850.00"));
        alertEvent.setAlertMessage("Breached");
        alertEvent.setTriggeredAt(now);
        assertEquals("e1", alertEvent.getEventId());
        assertEquals("UPPER_CROSSED", alertEvent.getBreachType());

        StockValuationDto sv = new StockValuationDto();
        sv.setStockId(2L);
        sv.setTickerSymbol("TCS");
        sv.setCompanyName("Tata Consultancy Services");
        sv.setExchange("NSE");
        sv.setSector("IT");
        sv.setQuantity(10);
        sv.setBuyPrice(new BigDecimal("3500.00"));
        sv.setCurrentPrice(new BigDecimal("3800.00"));
        sv.setLivePriceAvailable(true);
        sv.setPriceSource("KAFKA_LIVE");
        sv.setPriceTimestamp(now);
        sv.setInvestedAmount(new BigDecimal("35000.00"));
        sv.setCurrentValuation(new BigDecimal("38000.00"));
        sv.setGainOrLossAmount(new BigDecimal("3000.00"));
        sv.setGainOrLossPercent(new BigDecimal("8.57"));
        sv.setPerformanceStatus("GAIN");
        sv.setUpperThresholdPercent(new BigDecimal("10.00"));
        sv.setLowerThresholdPercent(new BigDecimal("-5.00"));
        sv.setUpperTargetPrice(new BigDecimal("3850.00"));
        sv.setLowerTargetPrice(new BigDecimal("3325.00"));
        sv.setThresholdCrossed(false);
        sv.setThresholdStatus("WITHIN_THRESHOLD");
        sv.setThresholdMessage("Within range");
        assertEquals("TCS", sv.getTickerSymbol());
        assertEquals("Tata Consultancy Services", sv.getCompanyName());
        assertEquals("NSE", sv.getExchange());
        assertEquals("IT", sv.getSector());
        assertEquals(now, sv.getPriceTimestamp());
        assertEquals(new BigDecimal("10.00"), sv.getUpperThresholdPercent());
        assertEquals(new BigDecimal("-5.00"), sv.getLowerThresholdPercent());
        assertEquals("Within range", sv.getThresholdMessage());

        PortfolioSummaryDto ps = new PortfolioSummaryDto();
        ps.setMessage("Summary");
        ps.setUserId("u@example.com");
        ps.setTotalStocksCount(1);
        ps.setTotalQuantity(10);
        ps.setTotalInvestedAmount(new BigDecimal("35000.00"));
        ps.setOverallCurrentValuation(new BigDecimal("38000.00"));
        ps.setOverallGainOrLossAmount(new BigDecimal("3000.00"));
        ps.setOverallGainOrLossPercent(new BigDecimal("8.57"));
        ps.setOverallPerformanceStatus("GAIN");
        ps.setThresholdsCrossedCount(0L);
        ps.setEvaluatedAt(now);
        ps.setStocks(Collections.emptyList());
        assertEquals("Summary", ps.getMessage());
        assertEquals(now, ps.getEvaluatedAt());
        assertEquals(0L, ps.getThresholdsCrossedCount());
        assertEquals(10, ps.getTotalQuantity());
    }
}
