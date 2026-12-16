package com.portfolio.alert.service;

import com.portfolio.alert.dto.ThresholdAlertEvent;
import com.portfolio.alert.entity.EventSeverity;
import com.portfolio.alert.entity.MarketEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.format.DateTimeFormatter;

/**
 * Dispatches alert emails via Spring JavaMailSender when RabbitMQ delivers a threshold breach event.
 */
@Service
public class EmailNotificationServiceImpl implements EmailNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final DateTimeFormatter EMAIL_TIME_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss");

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

    @Override
    public boolean sendMarketEventEmail(MarketEvent event) {
        if (event == null || event.getUserId() == null || !event.getUserId().contains("@")) {
            return false;
        }

        String subject = String.format(
                "[Market Event - %s] %s: %s",
                event.getSeverity(), event.getTickerSymbol(), event.getTitle());

        String plainBody = buildMarketEventPlainBody(event);
        String htmlBody = buildMarketEventHtmlBody(event);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(event.getUserId().trim());
            helper.setSubject(subject);
            helper.setText(plainBody, htmlBody);

            mailSender.send(mimeMessage);
            auditLogger.info("ACTION=MARKET_EVENT_EMAIL_SENT | STATUS=SUCCESS | eventKey='{}' | to='{}' | ticker='{}' | type={} | severity={}",
                    event.getEventKey(), event.getUserId(), event.getTickerSymbol(),
                    event.getEventType(), event.getSeverity());
            return true;
        } catch (MailException | MessagingException ex) {
            logger.warn("Failed to send US12 market event email [eventKey='{}', to='{}', ticker='{}']: {}",
                    event.getEventKey(), event.getUserId(), event.getTickerSymbol(), ex.getMessage());
            return false;
        }
    }

    private String buildMarketEventPlainBody(MarketEvent event) {
        String unit = event.getMetricUnit() != null ? event.getMetricUnit() : "";
        return String.format(
                "Hello %s,%n%n"
                        + "An unusual market event was detected for %s:%n%n"
                        + "- Event: %s (%s)%n"
                        + "- Severity: %s%n"
                        + "- Summary: %s%n"
                        + "- Observed Value: %s %s%n"
                        + "- Rolling Baseline: %s %s%n"
                        + "- Current Price: %s%n"
                        + "- Portfolio Linked: %s%n"
                        + "- Detected At: %s%n%n"
                        + "Note: These signals are informational market analytics only and do not constitute investment advice.%n"
                        + "- Market Alert Service",
                event.getUserId(),
                event.getTickerSymbol(),
                event.getTitle(),
                event.getCategory() != null ? event.getCategory().getLabel() : "Signal",
                event.getSeverity(),
                event.getDescription(),
                event.getObservedValue() != null ? event.getObservedValue() : "N/A",
                unit,
                event.getBaselineValue() != null ? event.getBaselineValue() : "N/A",
                unit,
                event.getCurrentPrice() != null ? event.getCurrentPrice() : "N/A",
                event.isPortfolioLinked() ? "Yes" : "No",
                event.getDetectedAt() != null ? event.getDetectedAt().format(EMAIL_TIME_FORMAT) : "N/A"
        );
    }

    private String buildMarketEventHtmlBody(MarketEvent event) {
        String severityLabel = event.getSeverity() != null ? event.getSeverity().name() : "INFO";
        String badgeBg;
        String badgeColor;
        String accentColor;
        if (event.getSeverity() == EventSeverity.CRITICAL) {
            badgeBg = "#fee2e2";
            badgeColor = "#b91c1c";
            accentColor = "#dc2626";
        } else if (event.getSeverity() == EventSeverity.HIGH) {
            badgeBg = "#ffedd5";
            badgeColor = "#c2410c";
            accentColor = "#ea580c";
        } else if (event.getSeverity() == EventSeverity.MEDIUM) {
            badgeBg = "#fef3c7";
            badgeColor = "#b45309";
            accentColor = "#d97706";
        } else {
            badgeBg = "#dbeafe";
            badgeColor = "#1d4ed8";
            accentColor = "#2563eb";
        }

        String categoryLabel = event.getCategory() != null ? event.getCategory().getLabel() : "Market Signal";
        String unit = event.getMetricUnit() != null && !event.getMetricUnit().isBlank() ? " " + event.getMetricUnit() : "";
        String observed = event.getObservedValue() != null ? event.getObservedValue() + unit : "N/A";
        String baseline = event.getBaselineValue() != null ? event.getBaselineValue() + unit : "N/A";
        String deviation = event.getDeviationPercent() != null ? event.getDeviationPercent() + "%" : "N/A";
        String currentPrice = event.getCurrentPrice() != null ? "&#8377;" + event.getCurrentPrice() : "N/A";
        String portfolioStatus = event.isPortfolioLinked()
                ? (event.getHoldingId() != null ? "Linked (Holding #" + event.getHoldingId() + ")" : "Yes (Portfolio Holding)")
                : "Watchlist / Market Feed";
        String detectedAt = event.getDetectedAt() != null ? event.getDetectedAt().format(EMAIL_TIME_FORMAT) : "Just now";
        String companySub = event.getCompanyName() != null && !event.getCompanyName().isBlank()
                ? " &middot; " + esc(event.getCompanyName())
                : "";

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head><meta charset="UTF-8" /></head>
                <body style="margin:0;padding:0;background-color:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a;">
                  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="background-color:#f1f5f9;padding:28px 14px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="600" cellspacing="0" cellpadding="0" style="max-width:600px;width:100%;background-color:#ffffff;border-radius:14px;overflow:hidden;border:1px solid #e2e8f0;box-shadow:0 4px 18px rgba(15,23,42,0.06);">
                          <tr>
                            <td style="background:linear-gradient(135deg,#0f172a 0%,#1e3a8a 100%);padding:22px 26px;">
                              <table role="presentation" width="100%" cellspacing="0" cellpadding="0">
                                <tr>
                                  <td>
                                    <div style="font-size:12px;letter-spacing:0.08em;text-transform:uppercase;color:#93c5fd;font-weight:700;">Portfolio Alerts &middot; US12 Signal</div>
                                    <div style="font-size:20px;font-weight:700;color:#ffffff;margin-top:4px;">{{TICKER}}{{COMPANY_SUB}}</div>
                                  </td>
                                  <td align="right" valign="middle">
                                    <span style="display:inline-block;padding:6px 12px;border-radius:999px;background-color:{{BADGE_BG}};color:{{BADGE_COLOR}};font-size:12px;font-weight:700;letter-spacing:0.04em;">{{SEVERITY}}</span>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="height:4px;background-color:{{ACCENT_COLOR}};font-size:0;line-height:0;">&nbsp;</td>
                          </tr>
                          <tr>
                            <td style="padding:24px 26px;">
                              <p style="margin:0 0 14px 0;font-size:14px;color:#475569;">Hello <strong style="color:#0f172a;">{{USER_ID}}</strong>,</p>
                              <div style="background-color:#f8fafc;border-left:4px solid {{ACCENT_COLOR}};border-radius:8px;padding:14px 16px;margin-bottom:20px;">
                                <div style="font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:0.06em;color:#64748b;">{{CATEGORY}}</div>
                                <div style="font-size:17px;font-weight:700;color:#0f172a;margin:4px 0 6px 0;">{{TITLE}}</div>
                                <div style="font-size:14px;line-height:1.5;color:#334155;">{{DESCRIPTION}}</div>
                              </div>
                              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="border-collapse:separate;border-spacing:0 10px;">
                                <tr>
                                  <td width="49%" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;vertical-align:top;">
                                    <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.05em;color:#64748b;font-weight:600;">Observed Value</div>
                                    <div style="font-size:16px;font-weight:700;color:#0f172a;margin-top:4px;">{{OBSERVED}}</div>
                                  </td>
                                  <td width="2%"></td>
                                  <td width="49%" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;vertical-align:top;">
                                    <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.05em;color:#64748b;font-weight:600;">Rolling Baseline</div>
                                    <div style="font-size:16px;font-weight:700;color:#0f172a;margin-top:4px;">{{BASELINE}}</div>
                                  </td>
                                </tr>
                                <tr>
                                  <td width="49%" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;vertical-align:top;">
                                    <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.05em;color:#64748b;font-weight:600;">Current Price</div>
                                    <div style="font-size:16px;font-weight:700;color:#0f172a;margin-top:4px;">{{CURRENT_PRICE}}</div>
                                  </td>
                                  <td width="2%"></td>
                                  <td width="49%" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;vertical-align:top;">
                                    <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.05em;color:#64748b;font-weight:600;">Deviation</div>
                                    <div style="font-size:16px;font-weight:700;color:{{ACCENT_COLOR}};margin-top:4px;">{{DEVIATION}}</div>
                                  </td>
                                </tr>
                                <tr>
                                  <td width="49%" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;vertical-align:top;">
                                    <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.05em;color:#64748b;font-weight:600;">Portfolio Link</div>
                                    <div style="font-size:13px;font-weight:600;color:#0f172a;margin-top:4px;">{{PORTFOLIO_LINK}}</div>
                                  </td>
                                  <td width="2%"></td>
                                  <td width="49%" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px 14px;vertical-align:top;">
                                    <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.05em;color:#64748b;font-weight:600;">Detected At</div>
                                    <div style="font-size:13px;font-weight:600;color:#0f172a;margin-top:4px;">{{DETECTED_AT}}</div>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f8fafc;border-top:1px solid #e2e8f0;padding:16px 26px;">
                              <div style="font-size:11px;line-height:1.5;color:#64748b;">
                                Note: These signals are informational market analytics only and do not guarantee future performance or constitute investment advice.
                              </div>
                              <div style="font-size:12px;font-weight:600;color:#475569;margin-top:6px;">Market Alert Service</div>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """
                .replace("{{TICKER}}", esc(event.getTickerSymbol()))
                .replace("{{COMPANY_SUB}}", companySub)
                .replace("{{BADGE_BG}}", badgeBg)
                .replace("{{BADGE_COLOR}}", badgeColor)
                .replace("{{ACCENT_COLOR}}", accentColor)
                .replace("{{SEVERITY}}", esc(severityLabel))
                .replace("{{USER_ID}}", esc(event.getUserId()))
                .replace("{{CATEGORY}}", esc(categoryLabel))
                .replace("{{TITLE}}", esc(event.getTitle()))
                .replace("{{DESCRIPTION}}", esc(event.getDescription()))
                .replace("{{OBSERVED}}", esc(observed))
                .replace("{{BASELINE}}", esc(baseline))
                .replace("{{CURRENT_PRICE}}", currentPrice)
                .replace("{{DEVIATION}}", esc(deviation))
                .replace("{{PORTFOLIO_LINK}}", esc(portfolioStatus))
                .replace("{{DETECTED_AT}}", esc(detectedAt));
    }

    private String esc(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }
}
