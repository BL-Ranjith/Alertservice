package com.portfolio.alert.rabbitmq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.alert.config.OpenApiConfig;
import com.portfolio.alert.config.RabbitMqConfig;
import com.portfolio.alert.controller.AlertNotificationController;
import com.portfolio.alert.dto.LivePriceResponse;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.scheduler.LivePriceSyncScheduler;
import com.portfolio.alert.service.AlertHistoryService;
import com.portfolio.alert.service.EmailNotificationService;
import com.portfolio.alert.service.EmailNotificationServiceImpl;
import com.portfolio.alert.service.LivePriceService;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlertRabbitMqAndMailTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private JavaMailSender javaMailSender;

    @Mock
    private EmailNotificationService emailNotificationService;

    @Mock
    private LivePriceService livePriceService;

    @Mock
    private AlertHistoryService alertHistoryService;

    @Test
    @DisplayName("RabbitMqConfig creates exchange, queue, binding, and JSON template")
    void rabbitMqConfig_CreatesBeans() {
        RabbitMqConfig config = new RabbitMqConfig();
        ReflectionTestUtils.setField(config, "exchangeName", "portfolio.alert.exchange");
        ReflectionTestUtils.setField(config, "queueName", "portfolio.alert.email.queue");
        ReflectionTestUtils.setField(config, "routingKey", "portfolio.alert.email");

        DirectExchange exchange = config.alertExchange();
        Queue queue = config.alertEmailQueue();
        Binding binding = config.alertEmailBinding(queue, exchange);
        MessageConverter converter = config.jacksonMessageConverter(new ObjectMapper());
        RabbitTemplate template = config.rabbitTemplate(mock(ConnectionFactory.class), converter);

        assertEquals("portfolio.alert.exchange", exchange.getName());
        assertEquals("portfolio.alert.email.queue", queue.getName());
        assertEquals("portfolio.alert.email", binding.getRoutingKey());
        assertSame(converter, template.getMessageConverter());
    }

    @Test
    @DisplayName("AlertEventProducer publishes to RabbitMQ and catches broker errors gracefully")
    void alertEventProducer_PublishAndError() {
        AlertEventProducer producer = new AlertEventProducer(
                rabbitTemplate, "portfolio.alert.exchange", "portfolio.alert.email");

        ThresholdAlertEvent event = sampleEvent();
        assertTrue(producer.publishThresholdAlert(event));
        verify(rabbitTemplate, times(1))
                .convertAndSend("portfolio.alert.exchange", "portfolio.alert.email", event);

        doThrow(new RuntimeException("RabbitMQ down"))
                .when(rabbitTemplate).convertAndSend("portfolio.alert.exchange", "portfolio.alert.email", event);
        assertFalse(producer.publishThresholdAlert(event));
        assertFalse(producer.publishThresholdAlert(null));
    }

    @Test
    @DisplayName("AlertEmailConsumer delegates event to EmailNotificationService and clears MDC")
    void alertEmailConsumer_ConsumesAndClearsMdc() {
        AlertEmailConsumer consumer = new AlertEmailConsumer(emailNotificationService);
        ThresholdAlertEvent event = sampleEvent();

        consumer.handleThresholdAlert(event);

        verify(emailNotificationService, times(1)).sendThresholdAlertEmail(event);
        assertNull(MDC.get("traceId"));
        assertNull(MDC.get("userId"));
    }

    @Test
    @DisplayName("EmailNotificationServiceImpl sends styled HTML email, records alert history when thresholdId present, and skips missing recipient")
    void emailService_SendsMail() throws Exception {
        EmailNotificationServiceImpl service = new EmailNotificationServiceImpl(
                javaMailSender, "alerts@portfolio.local", alertHistoryService);
        MimeMessage mimeMessage = new MimeMessage((Session) null);
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);

        ThresholdAlertEvent event = sampleEvent();
        event.setThresholdId(55L);

        service.sendThresholdAlertEmail(event);

        verify(javaMailSender, times(1)).send(mimeMessage);
        verify(alertHistoryService, times(1)).recordTriggeredAlert(event);
        assertEquals("alerts@portfolio.local", mimeMessage.getFrom()[0].toString());
        assertEquals("user@example.com", mimeMessage.getAllRecipients()[0].toString());
        assertEquals("📈 RELIANCE +15.00% · Target Hit at ₹115.00", mimeMessage.getSubject());

        String html = extractHtmlContent(mimeMessage);
        assertTrue(html.contains("RELIANCE"));
        assertTrue(html.contains("UPPER THRESHOLD CROSSED for RELIANCE"));
        assertTrue(html.contains("Upper Threshold Reached"));
        assertTrue(html.contains("tabular-nums"));

        ThresholdAlertEvent noEmail = sampleEvent();
        noEmail.setRecipientEmail(" ");
        service.sendThresholdAlertEmail(noEmail);
        verifyNoMoreInteractions(javaMailSender);
    }

    private String extractHtmlContent(MimeMessage message) throws Exception {
        message.saveChanges();
        return extractHtmlFromContent(message.getContent());
    }

    private String extractHtmlFromContent(Object content) throws Exception {
        if (content instanceof String s) {
            return s;
        }
        if (content instanceof Multipart mp) {
            for (int i = 0; i < mp.getCount(); i++) {
                var part = mp.getBodyPart(i);
                if (part instanceof MimeBodyPart mbp && mbp.isMimeType("text/html")) {
                    return mbp.getContent().toString();
                }
                String nested = extractHtmlFromContent(part.getContent());
                if (nested.contains("<html") || nested.contains("<table")) {
                    return nested;
                }
            }
        }
        return "";
    }

    @Test
    @DisplayName("LivePriceSyncScheduler invokes LivePriceService.syncFromExternalApi")
    void scheduler_InvokesSync() {
        LivePriceSyncScheduler scheduler = new LivePriceSyncScheduler(livePriceService);
        when(livePriceService.syncFromExternalApi()).thenReturn(List.of(new LivePriceResponse()));

        scheduler.syncLivePrices();
        verify(livePriceService, times(1)).syncFromExternalApi();
    }

    @Test
    @DisplayName("OpenApiConfig and AlertNotificationController support Swagger UI email testing")
    void swaggerAndTestEmailEndpoint_Work() {
        OpenApiConfig openApiConfig = new OpenApiConfig();
        assertEquals("Market Alert Service API", openApiConfig.marketAlertOpenAPI().getInfo().getTitle());
        assertEquals("/", openApiConfig.marketAlertOpenAPI().getServers().get(0).getUrl());

        ReflectionTestUtils.setField(openApiConfig, "swaggerServerUrl", "https://market-alert-service.onrender.com/");
        assertEquals("https://market-alert-service.onrender.com", openApiConfig.marketAlertOpenAPI().getServers().get(0).getUrl());

        AlertEventProducer producer = mock(AlertEventProducer.class);
        AlertNotificationController controller = new AlertNotificationController(producer, emailNotificationService);

        when(producer.publishThresholdAlert(any(ThresholdAlertEvent.class))).thenReturn(true);
        var queued = controller.sendTestEmail("test@example.com", true);
        assertEquals(202, queued.getStatusCode().value());
        assertEquals("QUEUED", queued.getBody().get("status"));

        when(producer.publishThresholdAlert(any(ThresholdAlertEvent.class))).thenReturn(false);
        var failed = controller.sendTestEmail("test@example.com", true);
        assertEquals(503, failed.getStatusCode().value());

        var direct = controller.sendTestEmail("test@example.com", false);
        assertEquals(200, direct.getStatusCode().value());
        assertEquals("SENT", direct.getBody().get("status"));
        verify(emailNotificationService, times(1)).sendThresholdAlertEmail(any(ThresholdAlertEvent.class));
    }

    private ThresholdAlertEvent sampleEvent() {
        ThresholdAlertEvent event = new ThresholdAlertEvent();
        event.setEventId("evt-1");
        event.setUserId("user@example.com");
        event.setRecipientEmail("user@example.com");
        event.setStockId(1L);
        event.setTickerSymbol("RELIANCE");
        event.setCompanyName("Reliance Industries");
        event.setQuantity(10);
        event.setBuyPrice(new BigDecimal("100.00"));
        event.setCurrentPrice(new BigDecimal("115.00"));
        event.setGainOrLossAmount(new BigDecimal("150.00"));
        event.setGainOrLossPercent(new BigDecimal("15.00"));
        event.setBreachType("UPPER_CROSSED");
        event.setThresholdLimitPercent(new BigDecimal("10.00"));
        event.setTargetPrice(new BigDecimal("110.00"));
        event.setAlertMessage("UPPER THRESHOLD CROSSED for RELIANCE");
        event.setTriggeredAt(LocalDateTime.now());
        return event;
    }
}
