package com.portfolio.alert.kafka;

import com.portfolio.alert.config.KafkaConfig;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.StockPriceEvent;
import com.portfolio.alert.service.LivePriceService;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockPriceKafkaTest {

    @Mock
    private KafkaTemplate<String, StockPriceEvent> kafkaTemplate;

    @Mock
    private LivePriceService livePriceService;

    @Test
    @DisplayName("KafkaConfig creates stock-prices NewTopic bean")
    void kafkaConfig_CreatesTopic() {
        KafkaConfig config = new KafkaConfig();
        ReflectionTestUtils.setField(config, "stockPricesTopic", "stock-prices");
        NewTopic topic = config.stockPricesTopic();
        assertEquals("stock-prices", topic.name());
        assertEquals(1, topic.numPartitions());
        assertEquals((short) 1, topic.replicationFactor());
    }

    @Test
    @DisplayName("Producer publishes normalized StockPriceEvent to Kafka topic and returns metadata")
    @SuppressWarnings("unchecked")
    void producer_PublishStockPrice_Success() {
        StockPriceProducer producer = new StockPriceProducer(kafkaTemplate, "stock-prices");
        SendResult<String, StockPriceEvent> sendResult = mock(SendResult.class);
        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition("stock-prices", 0), 0L, 5, 0L, 0, 0);
        when(sendResult.getRecordMetadata()).thenReturn(metadata);
        when(kafkaTemplate.send(eq("stock-prices"), eq("RELIANCE"), any(StockPriceEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        StockPriceEvent event = new StockPriceEvent("reliance", new BigDecimal("2950.50"), null);
        String result = producer.publishStockPrice(event);

        assertTrue(result.contains("stock-prices"));
        assertTrue(result.contains("RELIANCE"));
        assertTrue(result.contains("offset=5"));
    }

    @Test
    @DisplayName("Producer wraps broker failure in IllegalStateException")
    void producer_PublishStockPrice_FailureThrows() {
        StockPriceProducer producer = new StockPriceProducer(kafkaTemplate, "stock-prices");
        CompletableFuture<SendResult<String, StockPriceEvent>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new RuntimeException("Broker unavailable"));

        when(kafkaTemplate.send(eq("stock-prices"), eq("TCS"), any(StockPriceEvent.class)))
                .thenReturn(failed);

        StockPriceEvent event = new StockPriceEvent("TCS", new BigDecimal("4100.00"), LocalDateTime.now());
        assertThrows(IllegalStateException.class, () -> producer.publishStockPrice(event));
    }

    @Test
    @DisplayName("Consumer delegates live event to LivePriceService and clears MDC")
    void consumer_ConsumeStockPrice_Success() {
        StockPriceConsumer consumer = new StockPriceConsumer(livePriceService);
        StockPriceEvent event = new StockPriceEvent("INFY", new BigDecimal("1850.00"), LocalDateTime.now());
        when(livePriceService.recordLivePrice(event)).thenReturn(new LivePriceResponse());

        consumer.consumeStockPrice(event);

        verify(livePriceService, times(1)).recordLivePrice(event);
        assertNull(MDC.get("traceId"));
        assertNull(MDC.get("userId"));
    }
}
