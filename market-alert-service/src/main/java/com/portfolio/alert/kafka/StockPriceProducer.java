package com.portfolio.alert.kafka;

import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.util.ThresholdHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * Kafka Producer for publishing test/simulated live stock prices to the `stock-prices` topic.
 */
@Service
public class StockPriceProducer {

    private static final Logger logger = LoggerFactory.getLogger(StockPriceProducer.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");

    private final KafkaTemplate<String, StockPriceEvent> kafkaTemplate;
    private final String stockPricesTopic;

    public StockPriceProducer(
            KafkaTemplate<String, StockPriceEvent> kafkaTemplate,
            @Value("${app.kafka.topics.stock-prices:stock-prices}") String stockPricesTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.stockPricesTopic = stockPricesTopic;
    }

    public String publishStockPrice(StockPriceEvent event) {
        String normalizedTicker = ThresholdHelper.normalizeTickerSymbol(event.getTickerSymbol());
        LocalDateTime eventTime = event.getTimestamp() != null ? event.getTimestamp() : LocalDateTime.now();

        StockPriceEvent payload = new StockPriceEvent(normalizedTicker, event.getPrice(), eventTime);

        try {
            SendResult<String, StockPriceEvent> result = kafkaTemplate
                    .send(stockPricesTopic, normalizedTicker, payload)
                    .get(5, TimeUnit.SECONDS);

            int partition = result.getRecordMetadata().partition();
            long offset = result.getRecordMetadata().offset();

            auditLogger.info("ACTION=KAFKA_PUBLISH_PRICE | STATUS=SUCCESS | topic='{}' | ticker='{}' | price={} | partition={} | offset={}",
                    stockPricesTopic, normalizedTicker, payload.getPrice(), partition, offset);

            return String.format(
                    "Published live stock price to Kafka topic '%s' (partition=%d, offset=%d): ticker='%s', price=%s.",
                    stockPricesTopic, partition, offset, normalizedTicker, payload.getPrice());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            logger.error("Interrupted while publishing stock price for ticker '{}'", normalizedTicker, ex);
            throw new IllegalStateException("Interrupted while publishing stock price to Kafka", ex);
        } catch (Exception ex) {
            logger.error("Failed to publish stock price for ticker '{}' to Kafka topic '{}': {}",
                    normalizedTicker, stockPricesTopic, ex.getMessage(), ex);
            throw new IllegalStateException("Failed to publish stock price to Kafka broker: " + ex.getMessage(), ex);
        }
    }
}
