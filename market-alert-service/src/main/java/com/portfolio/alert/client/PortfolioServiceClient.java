package com.portfolio.alert.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.exception.InvalidThresholdException;
import com.portfolio.alert.exception.ResourceNotFoundException;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * HTTP client for querying stock master data (including stockId) and user holdings
 * from portfolio-service instead of duplicating stocks/holdings tables locally.
 */
@Component
public class PortfolioServiceClient {

    private static final Logger logger = LoggerFactory.getLogger(PortfolioServiceClient.class);

    public record StockInfo(
            Long id,
            String tickerSymbol,
            String companyName,
            String exchange,
            String sector
    ) {}

    public record HoldingInfo(
            Long id,
            Long stockId,
            String tickerSymbol,
            String companyName,
            String exchange,
            String sector,
            Integer quantity,
            BigDecimal buyPrice,
            BigDecimal livePrice
    ) {
        public HoldingInfo(
                Long id,
                Long stockId,
                String tickerSymbol,
                String companyName,
                String exchange,
                String sector,
                Integer quantity,
                BigDecimal buyPrice) {
            this(id, stockId, tickerSymbol, companyName, exchange, sector, quantity, buyPrice, null);
        }
    }

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String portfolioServiceUrl;
    private final Map<String, StockInfo> stockCacheByTicker = new ConcurrentHashMap<>();

    @Autowired
    public PortfolioServiceClient(
            ObjectMapper objectMapper,
            @Value("${app.portfolio-service.url:http://localhost:8083}") String portfolioServiceUrl) {
        this(buildDefaultRestClient(portfolioServiceUrl), objectMapper, portfolioServiceUrl);
    }

    public PortfolioServiceClient(RestClient restClient, ObjectMapper objectMapper, String portfolioServiceUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.portfolioServiceUrl = portfolioServiceUrl;
    }

    private static RestClient buildDefaultRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /**
     * Resolves stock metadata (including stockId) from portfolio-service for the given ticker symbol.
     * Throws ResourceNotFoundException if the ticker does not exist in portfolio-service.
     */
    public StockInfo resolveRequiredStockByTicker(String tickerSymbol) {
        String normalized = normalizeTicker(tickerSymbol);
        if (normalized == null || normalized.isBlank()) {
            throw new InvalidThresholdException("Ticker symbol must not be blank.");
        }

        StockInfo cached = stockCacheByTicker.get(normalized);
        if (cached != null) {
            return cached;
        }

        List<StockInfo> candidates = fetchStocks("/api/stocks/search?q={query}", normalized);
        Optional<StockInfo> match = findExactTickerMatch(candidates, normalized);

        if (match.isEmpty()) {
            candidates = fetchStocks("/api/stocks", null);
            match = findExactTickerMatch(candidates, normalized);
        }

        return match.orElseThrow(() -> new ResourceNotFoundException(
                "Stock not found in portfolio-service for ticker '" + normalized + "'"));
    }

    /**
     * Best-effort stock lookup used during background live-price sync; returns empty if unavailable.
     */
    public Optional<StockInfo> findStockByTickerIfAvailable(String tickerSymbol) {
        String normalized = normalizeTicker(tickerSymbol);
        if (normalized == null || normalized.isBlank()) {
            return Optional.empty();
        }
        StockInfo cached = stockCacheByTicker.get(normalized);
        if (cached != null) {
            return Optional.of(cached);
        }
        try {
            List<StockInfo> all = fetchStocks("/api/stocks", null);
            return findExactTickerMatch(all, normalized);
        } catch (Exception ex) {
            logger.debug("Skipping stock lookup for '{}' while portfolio-service is unavailable: {}",
                    normalized, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Fetches the user's holdings from portfolio-service (`GET /api/portfolio/holdings` with `X-User-Id`).
     */
    public List<HoldingInfo> getUserHoldings(String userId) {
        String normalizedUser = ThresholdHelper.normalizeUserId(userId);
        if (normalizedUser == null || normalizedUser.isBlank()) {
            return Collections.emptyList();
        }

        try {
            String rawJson = restClient.get()
                    .uri("/api/portfolio/holdings")
                    .header("X-User-Id", normalizedUser)
                    .retrieve()
                    .body(String.class);

            if (rawJson == null || rawJson.isBlank()) {
                return Collections.emptyList();
            }

            JsonNode root = objectMapper.readTree(rawJson);
            JsonNode holdingsNode = root.has("holdings") ? root.get("holdings") : root;
            if (holdingsNode == null || !holdingsNode.isArray()) {
                return Collections.emptyList();
            }

            List<HoldingInfo> result = new ArrayList<>();
            for (JsonNode item : holdingsNode) {
                HoldingInfo info = parseHoldingNode(item);
                if (info != null) {
                    result.add(info);
                }
            }
            return result;
        } catch (RestClientResponseException ex) {
            logger.warn("portfolio-service returned HTTP {} when fetching holdings for user '{}': {}",
                    ex.getStatusCode().value(), normalizedUser, ex.getResponseBodyAsString());
            throw new IllegalStateException(
                    "Unable to fetch holdings from portfolio-service (HTTP " + ex.getStatusCode().value() + ")", ex);
        } catch (Exception ex) {
            logger.warn("Failed to connect to portfolio-service [{}] for user '{}' holdings: {}",
                    portfolioServiceUrl, normalizedUser, ex.getMessage());
            throw new IllegalStateException(
                    "portfolio-service is unreachable while fetching holdings: " + ex.getMessage(), ex);
        }
    }

    private List<StockInfo> fetchStocks(String path, String queryParam) {
        try {
            String rawJson = queryParam != null
                    ? restClient.get().uri(path, queryParam).retrieve().body(String.class)
                    : restClient.get().uri(path).retrieve().body(String.class);

            if (rawJson == null || rawJson.isBlank()) {
                return Collections.emptyList();
            }

            JsonNode root = objectMapper.readTree(rawJson);
            if (root == null || !root.isArray()) {
                return Collections.emptyList();
            }

            List<StockInfo> stocks = new ArrayList<>();
            for (JsonNode item : root) {
                StockInfo info = parseStockNode(item);
                if (info != null) {
                    stocks.add(info);
                    stockCacheByTicker.put(info.tickerSymbol(), info);
                }
            }
            return stocks;
        } catch (RestClientResponseException ex) {
            logger.warn("portfolio-service returned HTTP {} for [{}]: {}",
                    ex.getStatusCode().value(), path, ex.getResponseBodyAsString());
            throw new IllegalStateException(
                    "Unable to fetch stock data from portfolio-service (HTTP " + ex.getStatusCode().value() + ")", ex);
        } catch (Exception ex) {
            logger.warn("Failed to connect to portfolio-service [{}] at {}: {}",
                    portfolioServiceUrl, path, ex.getMessage());
            throw new IllegalStateException(
                    "portfolio-service is unreachable while fetching stocks: " + ex.getMessage(), ex);
        }
    }

    private Optional<StockInfo> findExactTickerMatch(List<StockInfo> candidates, String normalizedTicker) {
        return candidates.stream()
                .filter(s -> s.tickerSymbol() != null && s.tickerSymbol().equalsIgnoreCase(normalizedTicker))
                .findFirst();
    }

    private StockInfo parseStockNode(JsonNode item) {
        if (item == null || !item.isObject()) {
            return null;
        }
        Long id = item.hasNonNull("id") ? item.get("id").asLong() : null;
        String ticker = normalizeTicker(textOrNull(item, "tickerSymbol"));
        if (id == null || ticker == null || ticker.isBlank()) {
            return null;
        }
        String company = textOrNull(item, "companyName");
        String exchange = textOrNull(item, "exchange");
        String sector = textOrNull(item, "sector");
        return new StockInfo(id, ticker, company, exchange != null ? exchange : "NSE", sector);
    }

    private HoldingInfo parseHoldingNode(JsonNode item) {
        if (item == null || !item.isObject()) {
            return null;
        }
        String ticker = normalizeTicker(firstNonBlank(item, "ticker", "tickerSymbol", "symbol"));
        if (ticker == null || ticker.isBlank()) {
            return null;
        }

        Long holdingId = item.hasNonNull("id") ? item.get("id").asLong() : null;
        Long stockId = item.hasNonNull("stockId") ? item.get("stockId").asLong() : null;
        String company = firstNonBlank(item, "company", "companyName");
        String exchange = textOrNull(item, "exchange");
        String sector = textOrNull(item, "sector");
        Integer quantity = item.hasNonNull("quantity") ? item.get("quantity").asInt() : null;
        BigDecimal buyPrice = item.hasNonNull("buyPrice")
                ? item.get("buyPrice").decimalValue().setScale(2, RoundingMode.HALF_UP)
                : null;
        BigDecimal livePrice = firstDecimal(item, "livePrice", "currentPrice");

        if (stockId == null || exchange == null || sector == null || company == null) {
            Optional<StockInfo> stockOpt = findStockByTickerIfAvailable(ticker);
            if (stockOpt.isPresent()) {
                StockInfo s = stockOpt.get();
                if (stockId == null) stockId = s.id();
                if (company == null) company = s.companyName();
                if (exchange == null) exchange = s.exchange();
                if (sector == null) sector = s.sector();
            }
        }

        return new HoldingInfo(
                holdingId,
                stockId,
                ticker,
                company != null ? company : ticker,
                exchange != null ? exchange : "NSE",
                sector,
                quantity != null ? quantity : 0,
                buyPrice != null ? buyPrice : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                livePrice
        );
    }

    private BigDecimal firstDecimal(JsonNode node, String... fields) {
        for (String field : fields) {
            if (node.hasNonNull(field) && node.get(field).isNumber()) {
                return node.get(field).decimalValue().setScale(2, RoundingMode.HALF_UP);
            }
        }
        return null;
    }

    private String normalizeTicker(String rawTicker) {
        return ExternalStockPriceClient.normalizeExternalTicker(rawTicker);
    }

    private String textOrNull(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private String firstNonBlank(JsonNode node, String... fields) {
        for (String field : fields) {
            if (node.hasNonNull(field)) {
                String value = node.get(field).asText();
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        }
        return null;
    }
}
