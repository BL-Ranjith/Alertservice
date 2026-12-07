package com.portfolio.alert.rabbitmq;

import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.filter.CorrelationIdFilter;
import com.portfolio.alert.service.EmailNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Consumes threshold breach events from RabbitMQ and triggers alert emails.
 */
@Component
public class AlertEmailConsumer {

    private static final Logger logger = LoggerFactory.getLogger(AlertEmailConsumer.class);

    private final EmailNotificationService emailNotificationService;

    public AlertEmailConsumer(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @RabbitListener(queues = "${app.rabbitmq.queue:portfolio.alert.email.queue}")
    public void handleThresholdAlert(ThresholdAlertEvent event) {
        MDC.put(CorrelationIdFilter.MDC_TRACE_ID_KEY,
                event != null && event.getEventId() != null ? event.getEventId() : UUID.randomUUID().toString());
        MDC.put(CorrelationIdFilter.MDC_USER_ID_KEY,
                event != null && event.getUserId() != null ? event.getUserId() : "RABBITMQ_ALERT");
        try {
            logger.info("Consumed RabbitMQ alert event: ticker='{}', to='{}', breach={}",
                    event != null ? event.getTickerSymbol() : null,
                    event != null ? event.getRecipientEmail() : null,
                    event != null ? event.getBreachType() : null);

            emailNotificationService.sendThresholdAlertEmail(event);
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_TRACE_ID_KEY);
            MDC.remove(CorrelationIdFilter.MDC_USER_ID_KEY);
        }
    }
}
