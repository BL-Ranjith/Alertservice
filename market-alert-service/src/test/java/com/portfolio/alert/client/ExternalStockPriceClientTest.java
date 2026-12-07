package com.portfolio.alert.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.dto.StockPriceEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ExternalStockPriceClientTest {

    private static final String TEST_URL = "http://10.7.60.155:8082/api/stocks/prices";
    private final ObjectMapper objectMapper = new ObjectMapper();

    private ExternalStockPriceClient createClient(RestClient.Builder builder) {
        return new ExternalStockPriceClient(builder.build(), objectMapper, TEST_URL);
    }

    @Test
    @DisplayName("ExternalStockPriceClient parses JSON array and strips .NS/.BO suffixes")
    void fetchLivePrices_JsonArray() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(TEST_URL)).andRespond(withSuccess(
                "[{\"tickerSymbol\":\"RELIANCE.NS\",\"price\":2950.50},"
                        + "{\"symbol\":\"TCS.BO\",\"currentPrice\":\"4,120.75\"}]",
                MediaType.APPLICATION_JSON));

        List<StockPriceEvent> events = createClient(builder).fetchLivePrices();
        assertEquals(2, events.size());
        assertEquals("RELIANCE", events.get(0).getTickerSymbol());
        assertEquals(new BigDecimal("2950.50"), events.get(0).getPrice());
        assertEquals("TCS", events.get(1).getTickerSymbol());
        assertEquals(new BigDecimal("4120.75"), events.get(1).getPrice());
        server.verify();
    }

    @Test
    @DisplayName("ExternalStockPriceClient parses JSON map and wrapped data objects")
    void fetchLivePrices_MapAndWrapped() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(TEST_URL)).andRespond(withSuccess(
                "{\"INFY\":1850.25,\"HDFCBANK\":{\"ltp\":1640.00}}",
                MediaType.APPLICATION_JSON));

        List<StockPriceEvent> mapEvents = createClient(builder).fetchLivePrices();
        assertEquals(2, mapEvents.size());
        server.verify();

        RestClient.Builder builder2 = RestClient.builder();
        MockRestServiceServer server2 = MockRestServiceServer.bindTo(builder2).build();
        server2.expect(requestTo(TEST_URL)).andRespond(withSuccess(
                "{\"data\":[{\"ticker\":\"WIPRO\",\"lastPrice\":520.00}]}",
                MediaType.APPLICATION_JSON));

        List<StockPriceEvent> wrapped = createClient(builder2).fetchLivePrices();
        assertEquals(1, wrapped.size());
        assertEquals("WIPRO", wrapped.get(0).getTickerSymbol());
        server2.verify();
    }

    @Test
    @DisplayName("ExternalStockPriceClient handles server errors and empty payloads gracefully")
    void fetchLivePrices_ErrorAndEmpty() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(TEST_URL)).andRespond(withServerError());

        assertTrue(createClient(builder).fetchLivePrices().isEmpty());
        server.verify();

        RestClient.Builder builder2 = RestClient.builder();
        MockRestServiceServer server2 = MockRestServiceServer.bindTo(builder2).build();
        server2.expect(requestTo(TEST_URL)).andRespond(withSuccess("", MediaType.TEXT_PLAIN));

        assertTrue(createClient(builder2).fetchLivePrices().isEmpty());
        assertNull(ExternalStockPriceClient.normalizeExternalTicker("  "));
        assertNull(ExternalStockPriceClient.normalizeExternalTicker(null));
    }
}
