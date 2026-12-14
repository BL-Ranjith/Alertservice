package com.portfolio.alert.service;

import com.portfolio.alert.dto.ThresholdAlertEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Dispatches alert emails via Spring JavaMailSender when RabbitMQ delivers a threshold breach event.
 */
@Service
public class EmailNotificationServiceImpl implements EmailNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final AlertHistoryService alertHistoryService;

    public EmailNotificationServiceImpl(
            JavaMailSender mailSender,
            @Value("${app.alert.from:alerts@portfolio.local}") String fromAddress) {
        this(mailSender, fromAddress, "", null);
    }

    public EmailNotificationServiceImpl(
            JavaMailSender mailSender,
            @Value("${app.alert.from:alerts@portfolio.local}") String fromAddress,
            AlertHistoryService alertHistoryService) {
        this(mailSender, fromAddress, "", alertHistoryService);
    }

    @Autowired
    public EmailNotificationServiceImpl(
            JavaMailSender mailSender,
            @Value("${app.alert.from:}") String fromAddress,
            @Value("${spring.mail.username:}") String mailUsername,
            AlertHistoryService alertHistoryService) {
        this.mailSender = mailSender;
        this.fromAddress = resolveFromAddress(fromAddress, mailUsername);
        this.alertHistoryService = alertHistoryService;
    }

    private String resolveFromAddress(String configuredFrom, String mailUsername) {
        if (configuredFrom != null && !configuredFrom.isBlank()) {
            return configuredFrom.trim();
        }
        if (mailUsername != null && !mailUsername.isBlank()) {
            return mailUsername.trim();
        }
        return "alerts@portfolio.local";
    }

    @Override
    public void sendThresholdAlertEmail(ThresholdAlertEvent event) {
        if (event == null || event.getRecipientEmail() == null || event.getRecipientEmail().isBlank()) {
            logger.warn("Skipping alert email dispatch - missing recipient email for event={}",
                    event != null ? event.getEventId() : null);
            return;
        }

        String subject = String.format(
                "[Portfolio Alert] %s for %s (%s%%)",
                event.getBreachType(), event.getTickerSymbol(), event.getGainOrLossPercent());

        java.math.BigDecimal currentValuation = event.getCurrentValuation();
        if (currentValuation == null && event.getCurrentPrice() != null && event.getQuantity() != null) {
            currentValuation = event.getCurrentPrice()
                    .multiply(java.math.BigDecimal.valueOf(event.getQuantity()))
                    .setScale(2, java.math.RoundingMode.HALF_UP);
        }

        String body = String.format(
                "Hello %s,%n%n"
                        + "%s%n%n"
                        + "Stock Summary:%n"
                        + "- Ticker: %s (%s)%n"
                        + "- Quantity Held: %d%n"
                        + "- Buy Price: %s%n"
                        + "- Current Live Price: %s%n"
                        + "- Current Valuation: %s%n"
                        + "- Gain / Loss: %s (%s%%)%n"
                        + "- Configured Threshold Limit: %s%% (Target Price: %s)%n%n"
                        + "Triggered At: %s%n"
                        + "- Market Alert Service",
                event.getUserId(),
                event.getAlertMessage(),
                event.getTickerSymbol(),
                event.getCompanyName() != null ? event.getCompanyName() : "NSE",
                event.getQuantity() != null ? event.getQuantity() : 0,
                event.getBuyPrice(),
                event.getCurrentPrice(),
                currentValuation != null ? currentValuation : "N/A",
                event.getGainOrLossAmount(),
                event.getGainOrLossPercent(),
                event.getThresholdLimitPercent(),
                event.getTargetPrice(),
                event.getTriggeredAt()
        );

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(fromAddress);
        mail.setTo(event.getRecipientEmail());
        mail.setSubject(subject);
        mail.setText(body);

        try {
            mailSender.send(mail);
            auditLogger.info("ACTION=ALERT_EMAIL_SENT | STATUS=SUCCESS | eventId='{}' | to='{}' | ticker='{}' | breachType={} | change={}%",
                    event.getEventId(), event.getRecipientEmail(), event.getTickerSymbol(),
                    event.getBreachType(), event.getGainOrLossPercent());
            if (alertHistoryService != null) {
                try {
                    alertHistoryService.recordTriggeredAlert(event);
                } catch (Exception historyEx) {
                    logger.error("Email sent [eventId='{}'] but failed to record alert history: {}",
                            event.getEventId(), historyEx.getMessage(), historyEx);
                }
            }
        } catch (MailException ex) {
            logger.error("Failed to send alert email [eventId='{}', to='{}', ticker='{}']: {}",
                    event.getEventId(), event.getRecipientEmail(), event.getTickerSymbol(), ex.getMessage());
            if (alertHistoryService != null) {
                try {
                    alertHistoryService.markEmailFailed(event);
                } catch (Exception ignored) {
                }
            }
            throw ex;
        }
    }
}
