package com.portfolio.alert.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Kafka event payload representing a real-time stock price update from the market data / US4 microservice.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class StockPriceEvent {

    @NotBlank(message = "Ticker symbol must not be blank")
    @Size(max = 30, message = "Ticker symbol cannot exceed 30 characters")
    @JsonAlias({"ticker", "symbol"})
    private String tickerSymbol;

    @NotNull(message = "Stock price is required")
    @DecimalMin(value = "0.01", message = "Stock price must be greater than 0")
    @JsonAlias({"currentPrice", "ltp"})
    private BigDecimal price;

    @JsonAlias({"tradedVolume", "regularMarketVolume", "vol"})
    private Long volume;

    @JsonAlias({"prevClose"})
    private BigDecimal previousClose;

    @JsonAlias({"change", "pctChange"})
    private BigDecimal changePercent;

    private LocalDateTime timestamp;

    public StockPriceEvent() {
    }

    public StockPriceEvent(String tickerSymbol, BigDecimal price, LocalDateTime timestamp) {
        this.tickerSymbol = tickerSymbol;
        this.price = price;
        this.timestamp = timestamp;
    }

    public StockPriceEvent(String tickerSymbol, BigDecimal price, Long volume, LocalDateTime timestamp) {
        this.tickerSymbol = tickerSymbol;
        this.price = price;
        this.volume = volume;
        this.timestamp = timestamp;
    }

    public String getTickerSymbol() {
        return tickerSymbol;
    }

    public void setTickerSymbol(String tickerSymbol) {
        this.tickerSymbol = tickerSymbol;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public Long getVolume() {
        return volume;
    }

    public void setVolume(Long volume) {
        this.volume = volume;
    }

    public BigDecimal getPreviousClose() {
        return previousClose;
    }

    public void setPreviousClose(BigDecimal previousClose) {
        this.previousClose = previousClose;
    }

    public BigDecimal getChangePercent() {
        return changePercent;
    }

    public void setChangePercent(BigDecimal changePercent) {
        this.changePercent = changePercent;
    }
}
