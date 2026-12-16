package com.portfolio.alert.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * HTTP client that fetches real-time NSE stock prices from the friend's Stock API
 * (`http://10.7.60.155:8082/api/stocks/prices`) and normalizes JSON arrays or maps.
 */
@Component
public class ExternalStockPriceClient {

    private static final Logger logger = LoggerFactory.getLogger(ExternalStockPriceClient.class);

    private static final List<String> TICKER_KEYS = List.of("tickerSymbol", "ticker", "symbol", "stockSymbol");
    private static final List<String> PRICE_KEYS = List.of("price", "currentPrice", "ltp", "lastPrice", "closePrice");
    private static final List<String> VOLUME_KEYS = List.of("volume", "tradedVolume", "regularMarketVolume", "vol");
    private static final List<String> PREV_CLOSE_KEYS = List.of("previousClose", "prevClose");
    private static final List<String> CHANGE_KEYS = List.of("change", "changePercent", "pctChange");

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String stockPricesUrl;

    @Autowired
    public ExternalStockPriceClient(
            ObjectMapper objectMapper,
            @Value("${app.external.stock-prices-url:http://10.7.60.155:8082/api/stocks/prices}") String stockPricesUrl) {
        this(buildDefaultRestClient(), objectMapper, stockPricesUrl);
    }

    public ExternalStockPriceClient(RestClient restClient, ObjectMapper objectMapper, String stockPricesUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.stockPricesUrl = stockPricesUrl;
    }

    private static RestClient buildDefaultRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return RestClient.builder().requestFactory(factory).build();
    }

    public List<StockPriceEvent> fetchLivePrices() {
        try {
            String rawJson = restClient.get()
                    .uri(stockPricesUrl)
                    .retrieve()
                    .body(String.class);

            if (rawJson == null || rawJson.isBlank()) {
                logger.warn("Empty response received from live stock API [{}]", stockPricesUrl);
                return Collections.emptyList();
            }

            JsonNode root = objectMapper.readTree(rawJson);
            List<StockPriceEvent> events = parseRootNode(root, LocalDateTime.now());
            logger.info("Fetched {} live stock price(s) from [{}]", events.size(), stockPricesUrl);
            return events;
        } catch (Exception ex) {
            logger.warn("Unable to fetch live stock prices from [{}]: {}", stockPricesUrl, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private List<StockPriceEvent> parseRootNode(JsonNode root, LocalDateTime now) {
        List<StockPriceEvent> results = new ArrayList<>();
        if (root == null || root.isNull()) {
            return results;
        }

        if (root.isArray()) {
            for (JsonNode item : root) {
                parseArrayItem(item, now, results);
            }
            return results;
        }

        if (root.isObject()) {
            if (root.has("data")) {
                return parseRootNode(root.get("data"), now);
            }
            if (root.has("prices")) {
                return parseRootNode(root.get("prices"), now);
            }
            if (root.has("stocks")) {
                return parseRootNode(root.get("stocks"), now);
            }

            Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String ticker = normalizeExternalTicker(entry.getKey());
                JsonNode val = entry.getValue();
                if (val.isNumber() || val.isTextual()) {
                    BigDecimal price = parseBigDecimal(val);
                    if (ticker != null && price != null && price.compareTo(BigDecimal.ZERO) > 0) {
                        results.add(new StockPriceEvent(ticker, price, now));
                    }
                } else if (val.isObject()) {
                    BigDecimal price = extractPrice(val);
                    if (ticker != null && price != null && price.compareTo(BigDecimal.ZERO) > 0) {
                        results.add(buildStockPriceEvent(ticker, price, val, now));
                    }
                }
            }
        }
        return results;
    }

    private void parseArrayItem(JsonNode item, LocalDateTime now, List<StockPriceEvent> results) {
        if (item == null || !item.isObject()) {
            return;
        }
        String rawTicker = null;
        for (String key : TICKER_KEYS) {
            if (item.hasNonNull(key)) {
                rawTicker = item.get(key).asText();
                break;
            }
        }
        String ticker = normalizeExternalTicker(rawTicker);
        BigDecimal price = extractPrice(item);
        if (ticker != null && price != null && price.compareTo(BigDecimal.ZERO) > 0) {
            results.add(buildStockPriceEvent(ticker, price, item, now));
        }
    }

    private StockPriceEvent buildStockPriceEvent(String ticker, BigDecimal price, JsonNode node, LocalDateTime now) {
        StockPriceEvent event = new StockPriceEvent(ticker, price, now);
        event.setVolume(extractVolume(node));
        event.setPreviousClose(extractFirstDecimal(node, PREV_CLOSE_KEYS));
        event.setChangePercent(extractFirstDecimal(node, CHANGE_KEYS));
        return event;
    }

    private Long extractVolume(JsonNode node) {
        for (String key : VOLUME_KEYS) {
            if (node.hasNonNull(key)) {
                JsonNode val = node.get(key);
                if (val.isNumber()) {
                    long parsed = val.asLong(-1L);
                    return parsed >= 0 ? parsed : null;
                }
                if (val.isTextual()) {
                    try {
                        long parsed = Long.parseLong(val.asText().trim().replace(",", ""));
                        return parsed >= 0 ? parsed : null;
                    } catch (NumberFormatException ignored) {
                        // Skip malformed volume entry
                    }
                }
            }
        }
        return null;
    }

    private BigDecimal extractFirstDecimal(JsonNode node, List<String> keys) {
        for (String key : keys) {
            if (node.hasNonNull(key)) {
                BigDecimal parsed = parseBigDecimal(node.get(key));
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return null;
    }

    private BigDecimal extractPrice(JsonNode node) {
        for (String key : PRICE_KEYS) {
            if (node.hasNonNull(key)) {
                BigDecimal parsed = parseBigDecimal(node.get(key));
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return null;
    }

    private BigDecimal parseBigDecimal(JsonNode node) {
        try {
            if (node.isNumber()) {
                return node.decimalValue().setScale(2, RoundingMode.HALF_UP);
            }
            if (node.isTextual()) {
                String cleaned = node.asText().trim().replace(",", "");
                if (!cleaned.isEmpty()) {
                    return new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
                }
            }
        } catch (NumberFormatException ignored) {
            // Skip malformed price entry
        }
        return null;
    }

    public static String normalizeExternalTicker(String rawTicker) {
        String normalized = ThresholdHelper.normalizeTickerSymbol(rawTicker);
        if (normalized == null || normalized.isEmpty()) {
            return null;
        }
        if (normalized.endsWith(".NS") || normalized.endsWith(".BO")) {
            return normalized.substring(0, normalized.length() - 3);
        }
        return normalized;
    }
}
