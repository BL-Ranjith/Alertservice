package com.portfolio.alert.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.client.PortfolioServiceClient.HoldingInfo;
import com.portfolio.alert.client.PortfolioServiceClient.StockInfo;
import com.portfolio.alert.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PortfolioServiceClientTest {

    private static final String BASE_URL = "http://localhost:8083";
    private final ObjectMapper objectMapper = new ObjectMapper();

    private PortfolioServiceClient createClient(RestClient.Builder builder) {
        return new PortfolioServiceClient(builder.build(), objectMapper, BASE_URL);
    }

    @Test
    @DisplayName("PortfolioServiceClient resolves stockId by ticker from /api/stocks/search")
    void resolveRequiredStockByTicker_FindsStockAndCaches() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE_URL + "/api/stocks/search?q=RELIANCE"))
                .andRespond(withSuccess(
                        "[{\"id\":1,\"tickerSymbol\":\"RELIANCE\",\"companyName\":\"Reliance Industries Ltd\",\"exchange\":\"NSE\",\"sector\":\"Energy\"}]",
                        MediaType.APPLICATION_JSON));

        PortfolioServiceClient client = createClient(builder);
        StockInfo stock = client.resolveRequiredStockByTicker("reliance");

        assertEquals(1L, stock.id());
        assertEquals("RELIANCE", stock.tickerSymbol());
        assertEquals("Reliance Industries Ltd", stock.companyName());
        assertEquals("Energy", stock.sector());

        // Second call uses in-memory cache without hitting server again
        StockInfo cached = client.resolveRequiredStockByTicker("RELIANCE");
        assertEquals(1L, cached.id());
        server.verify();
    }

    @Test
    @DisplayName("PortfolioServiceClient throws ResourceNotFoundException when ticker does not exist")
    void resolveRequiredStockByTicker_NotFoundThrows() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE_URL + "/api/stocks/search?q=UNKNOWN"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE_URL + "/api/stocks"))
                .andRespond(withSuccess(
                        "[{\"id\":1,\"tickerSymbol\":\"RELIANCE\",\"companyName\":\"Reliance Industries Ltd\",\"exchange\":\"NSE\",\"sector\":\"Energy\"}]",
                        MediaType.APPLICATION_JSON));

        PortfolioServiceClient client = createClient(builder);
        assertThrows(ResourceNotFoundException.class, () -> client.resolveRequiredStockByTicker("UNKNOWN"));
        server.verify();
    }

    @Test
    @DisplayName("PortfolioServiceClient fetches user holdings and resolves stockId from portfolio-service")
    void getUserHoldings_ResolvesHoldingsAndStockIds() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        server.expect(requestTo(BASE_URL + "/api/portfolio/holdings"))
                .andExpect(header("X-User-Id", "tharun@gmail.com"))
                .andRespond(withSuccess(
                        "{\"holdings\":[{\"id\":10,\"ticker\":\"RELIANCE\",\"company\":\"Reliance Industries Ltd\",\"quantity\":5,\"buyPrice\":2400.00,\"livePrice\":2520.00}]}",
                        MediaType.APPLICATION_JSON));

        server.expect(requestTo(BASE_URL + "/api/stocks"))
                .andRespond(withSuccess(
                        "[{\"id\":1,\"tickerSymbol\":\"RELIANCE\",\"companyName\":\"Reliance Industries Ltd\",\"exchange\":\"NSE\",\"sector\":\"Energy\"}]",
                        MediaType.APPLICATION_JSON));

        PortfolioServiceClient client = createClient(builder);
        List<HoldingInfo> holdings = client.getUserHoldings("tharun@gmail.com");

        assertEquals(1, holdings.size());
        assertEquals(10L, holdings.get(0).id());
        assertEquals(1L, holdings.get(0).stockId());
        assertEquals("RELIANCE", holdings.get(0).tickerSymbol());
        assertEquals(5, holdings.get(0).quantity());
        assertEquals(new BigDecimal("2400.00"), holdings.get(0).buyPrice());
        assertEquals(new BigDecimal("2520.00"), holdings.get(0).livePrice());
        server.verify();
    }
}
