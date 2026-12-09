package com.portfolio.alert.controller;

import com.portfolio.alert.constants.ApiConstants;
import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.rabbitmq.AlertEventProducer;
import com.portfolio.alert.service.EmailNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Utility endpoint for testing SMTP email delivery and the RabbitMQ alert pipeline via Swagger UI / Postman.
 */
@RestController
@RequestMapping("/api/" + ApiConstants.API_VERSION + "/alerts")
@Validated
@Tag(name = "Alert Email Test (US10)", description = "Verify SMTP and RabbitMQ alert email delivery")
public class AlertNotificationController {

    private static final Logger logger = LoggerFactory.getLogger(AlertNotificationController.class);

    private final AlertEventProducer alertEventProducer;
    private final EmailNotificationService emailNotificationService;

    public AlertNotificationController(AlertEventProducer alertEventProducer,
                                       EmailNotificationService emailNotificationService) {
        this.alertEventProducer = alertEventProducer;
        this.emailNotificationService = emailNotificationService;
    }

    @PostMapping("/test-email")
    @Operation(
            summary = "Send a test alert email",
            description = "Tests email delivery. Set viaRabbitMq=true to test RabbitMQ Producer -> Consumer -> SMTP, "
                    + "or viaRabbitMq=false to test SMTP directly and see immediate errors if credentials fail."
    )
    public ResponseEntity<Map<String, Object>> sendTestEmail(
            @RequestParam @NotBlank @Email String to,
            @RequestParam(defaultValue = "true") boolean viaRabbitMq) {

        ThresholdAlertEvent event = new ThresholdAlertEvent();
        event.setEventId("test-" + UUID.randomUUID());
        event.setUserId(to.trim());
        event.setRecipientEmail(to.trim());
        event.setStockId(1L);
        event.setTickerSymbol("RELIANCE");
        event.setCompanyName("Reliance Industries Ltd");
        event.setQuantity(10);
        event.setBuyPrice(new BigDecimal("1000.00"));
        event.setCurrentPrice(new BigDecimal("1120.00"));
        event.setCurrentValuation(new BigDecimal("11200.00"));
        event.setGainOrLossAmount(new BigDecimal("1200.00"));
        event.setGainOrLossPercent(new BigDecimal("12.00"));
        event.setBreachType("UPPER_CROSSED");
        event.setThresholdLimitPercent(new BigDecimal("10.00"));
        event.setTargetPrice(new BigDecimal("1100.00"));
        event.setAlertMessage("TEST ALERT: RELIANCE reached 1120.00 (+12.00% vs buyPrice 1000.00).");
        event.setTriggeredAt(LocalDateTime.now());

        if (viaRabbitMq) {
            boolean published = alertEventProducer.publishThresholdAlert(event);
            if (!published) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                        "status", "FAILED",
                        "mode", "RABBITMQ",
                        "eventId", event.getEventId(),
                        "recipient", event.getRecipientEmail(),
                        "message", "Failed to publish test alert to RabbitMQ. Check that RabbitMQ is running on the configured host/port."
                ));
            }
            logger.info("Test alert queued via RabbitMQ: eventId={}, to={}", event.getEventId(), event.getRecipientEmail());
            return ResponseEntity.accepted().body(Map.of(
                    "status", "QUEUED",
                    "mode", "RABBITMQ",
                    "eventId", event.getEventId(),
                    "recipient", event.getRecipientEmail(),
                    "message", "Test alert published to RabbitMQ. Check logs (ACTION=ALERT_EMAIL_SENT) and your inbox."
            ));
        }

        emailNotificationService.sendThresholdAlertEmail(event);
        logger.info("Test alert sent directly via SMTP: eventId={}, to={}", event.getEventId(), event.getRecipientEmail());
        return ResponseEntity.ok(Map.of(
                "status", "SENT",
                "mode", "DIRECT_SMTP",
                "eventId", event.getEventId(),
                "recipient", event.getRecipientEmail(),
                "message", "Test alert email sent directly via SMTP."
        ));
    }
}
