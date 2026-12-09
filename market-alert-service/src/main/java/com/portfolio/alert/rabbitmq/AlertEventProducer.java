package com.portfolio.alert.rabbitmq;

import com.portfolio.alert.dto.ThresholdAlertEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Publishes threshold breach alert events to RabbitMQ so emails are dispatched asynchronously.
 */
@Service
public class AlertEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(AlertEventProducer.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String routingKey;

    public AlertEventProducer(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange:portfolio.alert.exchange}") String exchangeName,
            @Value("${app.rabbitmq.routing-key:portfolio.alert.email}") String routingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.routingKey = routingKey;
    }

    public boolean publishThresholdAlert(ThresholdAlertEvent event) {
        if (event == null) {
            logger.warn("Skipping RabbitMQ alert publish: event is null");
            return false;
        }
        try {
            rabbitTemplate.convertAndSend(exchangeName, routingKey, event);
            auditLogger.info("ACTION=RABBITMQ_ALERT_PUBLISHED | STATUS=SUCCESS | eventId='{}' | userId='{}' | to='{}' | ticker='{}' | breachType={}",
                    event.getEventId(), event.getUserId(), event.getRecipientEmail(),
                    event.getTickerSymbol(), event.getBreachType());
            return true;
        } catch (Exception ex) {
            logger.warn("Failed to publish threshold alert [eventId='{}', ticker='{}'] to RabbitMQ: {}",
                    event.getEventId(), event.getTickerSymbol(), ex.getMessage());
            return false;
        }
    }
}
