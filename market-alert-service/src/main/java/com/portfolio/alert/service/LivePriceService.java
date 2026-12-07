package com.portfolio.alert.service;

import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.StockPriceEvent;

import java.util.List;
import java.util.Optional;

/**
 * Service managing in-memory live stock prices (from friend's REST API & Kafka)
 * and triggering RabbitMQ alert events when active thresholds cross.
 */
public interface LivePriceService {

    LivePriceResponse recordLivePrice(StockPriceEvent event);

    List<LivePriceResponse> syncFromExternalApi();

    Optional<LivePriceResponse> getLatestPrice(String tickerSymbol);

    List<LivePriceResponse> getAllLatestPrices();
}
