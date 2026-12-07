package com.portfolio.alert.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.PortfolioSummaryDto;
import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.dto.StockValuationDto;
import com.portfolio.alert.exception.GlobalExceptionHandler;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.kafka.StockPriceProducer;
import com.portfolio.alert.service.LivePriceService;
import com.portfolio.alert.service.PortfolioValuationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PortfolioMonitoringController.class)
@Import(GlobalExceptionHandler.class)
class PortfolioMonitoringControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private PortfolioValuationService portfolioValuationService;

    @MockBean
    private LivePriceService livePriceService;

    @MockBean
    private StockPriceProducer stockPriceProducer;

    @Test
    @DisplayName("REST GET: /api/v2/portfolio/{userId} - returns 200 OK with overall & stock valuations")
    void getPortfolioSummary_ReturnsOk() throws Exception {
        StockValuationDto stockDto = new StockValuationDto();
        stockDto.setStockId(1L);
        stockDto.setTickerSymbol("RELIANCE");
        stockDto.setCompanyName("Reliance Industries");
        stockDto.setQuantity(10);
        stockDto.setBuyPrice(new BigDecimal("100.00"));
        stockDto.setCurrentPrice(new BigDecimal("120.00"));
        stockDto.setCurrentValuation(new BigDecimal("1200.00"));
        stockDto.setGainOrLossAmount(new BigDecimal("200.00"));
        stockDto.setGainOrLossPercent(new BigDecimal("20.00"));
        stockDto.setThresholdCrossed(true);
        stockDto.setThresholdStatus("UPPER_CROSSED");

        PortfolioSummaryDto summary = new PortfolioSummaryDto();
        summary.setMessage("Portfolio valuation computed");
        summary.setUserId("user101@example.com");
        summary.setTotalStocksCount(1);
        summary.setTotalQuantity(10);
        summary.setTotalInvestedAmount(new BigDecimal("1000.00"));
        summary.setOverallCurrentValuation(new BigDecimal("1200.00"));
        summary.setOverallGainOrLossAmount(new BigDecimal("200.00"));
        summary.setOverallGainOrLossPercent(new BigDecimal("20.00"));
        summary.setOverallPerformanceStatus("GAIN");
        summary.setThresholdsCrossedCount(1L);
        summary.setStocks(List.of(stockDto));

        when(portfolioValuationService.getPortfolioSummary("user101@example.com")).thenReturn(summary);

        mockMvc.perform(get("/api/v2/portfolio/user101@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("user101@example.com"))
                .andExpect(jsonPath("$.totalStocksCount").value(1))
                .andExpect(jsonPath("$.overallCurrentValuation").value(1200.00))
                .andExpect(jsonPath("$.overallGainOrLossPercent").value(20.00))
                .andExpect(jsonPath("$.stocks[0].thresholdCrossed").value(true))
                .andExpect(jsonPath("$.stocks[0].thresholdStatus").value("UPPER_CROSSED"));
    }

    @Test
    @DisplayName("REST GET: /api/v2/portfolio/{userId}/stocks/{stockId} - returns 200 OK and 404 Not Found")
    void getStockValuation_OkAndNotFound() throws Exception {
        StockValuationDto stockDto = new StockValuationDto();
        stockDto.setStockId(1L);
        stockDto.setTickerSymbol("RELIANCE");
        stockDto.setThresholdStatus("WITHIN_THRESHOLD");

        when(portfolioValuationService.getStockValuation("user101@example.com", 1L)).thenReturn(stockDto);
        when(portfolioValuationService.getStockValuation("user101@example.com", 99L))
                .thenThrow(new ResourceNotFoundException("Holding not found"));

        mockMvc.perform(get("/api/v2/portfolio/user101@example.com/stocks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tickerSymbol").value("RELIANCE"));

        mockMvc.perform(get("/api/v2/portfolio/user101@example.com/stocks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Holding not found"));
    }

    @Test
    @DisplayName("REST POST: /api/v2/portfolio/market-prices/publish - 202 Accepted and 400 Bad Request")
    void publishLivePrice_AcceptedAndValidation() throws Exception {
        StockPriceEvent validEvent = new StockPriceEvent("reliance", new BigDecimal("2950.50"), LocalDateTime.now());
        when(stockPriceProducer.publishStockPrice(any(StockPriceEvent.class)))
                .thenReturn("Published live stock price to Kafka topic 'stock-prices'");

        mockMvc.perform(post("/api/v2/portfolio/market-prices/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEvent)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.tickerSymbol").value("RELIANCE"))
                .andExpect(jsonPath("$.currentPrice").value(2950.50));

        StockPriceEvent invalidEvent = new StockPriceEvent("", new BigDecimal("0.00"), null);
        mockMvc.perform(post("/api/v2/portfolio/market-prices/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidEvent)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.tickerSymbol").exists())
                .andExpect(jsonPath("$.validationErrors.price").exists());
    }

    @Test
    @DisplayName("REST GET: /api/v2/portfolio/market-prices & /{tickerSymbol} - 200 OK and 404 Not Found")
    void getLivePrices_OkAndNotFound() throws Exception {
        LivePriceResponse item = new LivePriceResponse(
                "Latest live price", "TCS", 2L, new BigDecimal("4100.00"), LocalDateTime.now(), LocalDateTime.now());

        when(livePriceService.getAllLatestPrices()).thenReturn(List.of(item));
        when(livePriceService.getLatestPrice("TCS")).thenReturn(Optional.of(item));
        when(livePriceService.getLatestPrice("UNKNOWN")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v2/portfolio/market-prices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tickerSymbol").value("TCS"));

        mockMvc.perform(get("/api/v2/portfolio/market-prices/tcs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPrice").value(4100.00));

        mockMvc.perform(get("/api/v2/portfolio/market-prices/unknown"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("REST POST: /api/v2/portfolio/market-prices/sync - syncs live prices from friend API")
    void syncLivePricesFromFriendApi_ReturnsOk() throws Exception {
        LivePriceResponse syncedItem = new LivePriceResponse(
                "Synced", "RELIANCE", 1L, new BigDecimal("2950.50"), LocalDateTime.now(), LocalDateTime.now());
        when(livePriceService.syncFromExternalApi()).thenReturn(List.of(syncedItem));

        mockMvc.perform(post("/api/v2/portfolio/market-prices/sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tickerSymbol").value("RELIANCE"))
                .andExpect(jsonPath("$[0].currentPrice").value(2950.50));
    }
}
