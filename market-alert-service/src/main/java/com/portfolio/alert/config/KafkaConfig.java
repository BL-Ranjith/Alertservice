package com.portfolio.alert.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka topic configuration for real-time stock price streaming (US9).
 */
@Configuration
public class KafkaConfig {

    @Value("${app.kafka.topics.stock-prices:stock-price-updates}")
    private String stockPricesTopic;

    @Bean
    @ConditionalOnProperty(value = "app.kafka.admin.auto-create", havingValue = "true", matchIfMissing = false)
    public NewTopic stockPricesTopic() {
        return TopicBuilder.name(stockPricesTopic)
                .partitions(1)
                .replicas(1)
                .build();
    }
}
