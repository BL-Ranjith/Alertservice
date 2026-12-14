package com.portfolio.alert.kafka;

import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.LivePriceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Kafka Consumer listening on the `stock-prices` topic for live market data from external US4/price microservices.
 */
@Component
public class StockPriceConsumer {

    private static final Logger logger = LoggerFactory.getLogger(StockPriceConsumer.class);

    private final LivePriceService livePriceService;

    public StockPriceConsumer(LivePriceService livePriceService) {
        this.livePriceService = livePriceService;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.stock-prices:stock-price-updates}",
            groupId = "${spring.kafka.consumer.group-id:alert-service-group}"
    )
    public void consumeStockPrice(StockPriceEvent event) {
        MDC.put(CorrelationIdFilter.MDC_TRACE_ID_KEY, UUID.randomUUID().toString());
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY, "KAFKA_STREAM");
        try {
            logger.info("Received Kafka stock price event: ticker='{}', price={}",
                    event != null ? event.getTickerSymbol() : null,
                    event != null ? event.getPrice() : null);

            livePriceService.recordLivePrice(event);
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_TRACE_ID_KEY);
            MDC.remove(CorrelationIdFilter.MDC_USER_ID_KEY);
        }
    }
}
