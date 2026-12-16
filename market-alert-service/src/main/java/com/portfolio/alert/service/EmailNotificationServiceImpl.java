package com.portfolio.alert.service;

import com.portfolio.alert.dto.ThresholdAlertEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Dispatches alert emails via Spring JavaMailSender when RabbitMQ delivers a threshold breach event.
 */
@Service
public class EmailNotificationServiceImpl implements EmailNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);
    private static final Logger auditLogger = LoggerFactory.getLogger("AUDIT_LOGGER");
    private static final DateTimeFormatter EMAIL_TIME_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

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

        String subject = buildThresholdSubject(event);

        BigDecimal currentValuation = event.getCurrentValuation();
        if (currentValuation == null && event.getCurrentPrice() != null && event.getQuantity() != null) {
            currentValuation = event.getCurrentPrice()
                    .multiply(BigDecimal.valueOf(event.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
        }

        String plainBody = buildPlainThresholdBody(event, currentValuation);
        String htmlBody = buildHtmlThresholdBody(event, currentValuation);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            if (mimeMessage != null) {
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(fromAddress);
                helper.setTo(event.getRecipientEmail().trim());
                helper.setSubject(subject);
                helper.setText(plainBody, htmlBody);
                mailSender.send(mimeMessage);
            } else {
                SimpleMailMessage mail = new SimpleMailMessage();
                mail.setFrom(fromAddress);
                mail.setTo(event.getRecipientEmail().trim());
                mail.setSubject(subject);
                mail.setText(plainBody);
                mailSender.send(mail);
            }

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
        } catch (MessagingException ex) {
            logger.error("Failed to prepare alert email [eventId='{}', to='{}', ticker='{}']: {}",
                    event.getEventId(), event.getRecipientEmail(), event.getTickerSymbol(), ex.getMessage());
            markHistoryFailedSafely(event);
            throw new MailPreparationException("Failed to prepare HTML threshold alert email", ex);
        } catch (MailException ex) {
            logger.error("Failed to send alert email [eventId='{}', to='{}', ticker='{}']: {}",
                    event.getEventId(), event.getRecipientEmail(), event.getTickerSymbol(), ex.getMessage());
            markHistoryFailedSafely(event);
            throw ex;
        }
    }

    private String buildThresholdSubject(ThresholdAlertEvent event) {
        String ticker = event.getTickerSymbol() != null && !event.getTickerSymbol().isBlank()
                ? event.getTickerSymbol().trim().toUpperCase()
                : "STOCK";
        boolean isLower = event.getBreachType() != null
                && event.getBreachType().toUpperCase().contains("LOWER");
        String icon = isLower ? "📉" : "📈";
        String action = isLower ? "Drop Alert" : "Target Hit";

        BigDecimal pct = event.getGainOrLossPercent();
        String pctPart = "";
        if (pct != null) {
            String sign = pct.compareTo(BigDecimal.ZERO) > 0 ? "+" : "";
            pctPart = " " + sign + pct.setScale(2, RoundingMode.HALF_UP).toPlainString() + "%";
        }
        String pricePart = event.getCurrentPrice() != null
                ? " at ₹" + formatDecimal(event.getCurrentPrice())
                : "";
        return icon + " " + ticker + pctPart + " · " + action + pricePart;
    }

    private void markHistoryFailedSafely(ThresholdAlertEvent event) {
        if (alertHistoryService != null) {
            try {
                alertHistoryService.markEmailFailed(event);
            } catch (Exception ignored) {
            }
        }
    }

    private String buildPlainThresholdBody(ThresholdAlertEvent event, BigDecimal currentValuation) {
        return String.format(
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
    }

    private String buildHtmlThresholdBody(ThresholdAlertEvent event, BigDecimal currentValuation) {
        String breachType = event.getBreachType() != null ? event.getBreachType() : "THRESHOLD_ALERT";
        boolean isLower = breachType.toUpperCase().contains("LOWER");
        boolean isGain = event.getGainOrLossAmount() == null
                || event.getGainOrLossAmount().compareTo(BigDecimal.ZERO) >= 0;

        String badgeLabel = isLower ? "Lower Threshold Reached" : "Upper Threshold Reached";
        String badgeBg = isLower ? "#fef2f2" : "#ecfdf5";
        String badgeText = isLower ? "#b91c1c" : "#047857";
        String accentBorder = isLower ? "#f43f5e" : "#10b981";
        String gainColor = isGain ? "#047857" : "#be123c";
        String gainSign = isGain ? "+" : "";

        String ticker = esc(event.getTickerSymbol());
        String company = event.getCompanyName() != null && !event.getCompanyName().isBlank()
                ? esc(event.getCompanyName())
                : "NSE Listed Equity";
        String userName = event.getUserId() != null ? esc(event.getUserId()) : "Investor";
        String message = event.getAlertMessage() != null
                ? esc(event.getAlertMessage())
                : "Your configured price alert threshold has been reached.";
        String qty = String.valueOf(event.getQuantity() != null ? event.getQuantity() : 0);
        String buyPrice = formatInr(event.getBuyPrice());
        String currentPrice = formatInr(event.getCurrentPrice());
        String valuation = formatInr(currentValuation);
        String gainAmount = event.getGainOrLossAmount() != null
                ? gainSign + "&#8377;" + esc(formatDecimal(event.getGainOrLossAmount()))
                : "N/A";
        String gainPct = event.getGainOrLossPercent() != null
                ? gainSign + esc(event.getGainOrLossPercent().toPlainString()) + "%"
                : "";
        String thresholdPct = event.getThresholdLimitPercent() != null
                ? esc(event.getThresholdLimitPercent().toPlainString()) + "%"
                : "N/A";
        String targetPrice = formatInr(event.getTargetPrice());
        String triggeredAt = event.getTriggeredAt() != null
                ? esc(event.getTriggeredAt().format(EMAIL_TIME_FORMAT))
                : "Just now";
        String preheader = esc((isGain ? "Net Gain +" : "Net Loss ")
                + (event.getGainOrLossAmount() != null ? "₹" + formatDecimal(event.getGainOrLossAmount().abs()) : "")
                + " · Buy " + (event.getBuyPrice() != null ? "₹" + formatDecimal(event.getBuyPrice()) : "N/A")
                + " -> Live " + (event.getCurrentPrice() != null ? "₹" + formatDecimal(event.getCurrentPrice()) : "N/A")
                + " (" + qty + " shares)");

        String fontStack = "'Plus Jakarta Sans','Inter','Segoe UI',-apple-system,BlinkMacSystemFont,Roboto,'Helvetica Neue',Arial,sans-serif";

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700&display=swap" rel="stylesheet" />
                </head>
                <body style="margin:0;padding:0;background-color:#f8fafc;font-family:{{FONT_STACK}};color:#0f172a;-webkit-font-smoothing:antialiased;">
                  <div style="display:none;max-height:0;overflow:hidden;opacity:0;mso-hide:all;">{{PREHEADER}}</div>
                  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="background-color:#f8fafc;padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="560" cellspacing="0" cellpadding="0" style="max-width:560px;width:100%;background-color:#ffffff;border:1px solid #e2e8f0;border-radius:16px;overflow:hidden;box-shadow:0 6px 24px rgba(15,23,42,0.05);">
                          <tr>
                            <td style="padding:22px 28px 18px 28px;border-bottom:1px solid #f1f5f9;">
                              <table role="presentation" width="100%" cellspacing="0" cellpadding="0">
                                <tr>
                                  <td valign="middle">
                                    <span style="font-size:13px;font-weight:600;letter-spacing:0.04em;text-transform:uppercase;color:#64748b;">Portfolio Alerts</span>
                                  </td>
                                  <td align="right" valign="middle">
                                    <span style="display:inline-block;padding:5px 12px;border-radius:999px;background-color:{{BADGE_BG}};color:{{BADGE_TEXT}};font-size:12px;font-weight:600;letter-spacing:0.01em;">{{BADGE_LABEL}}</span>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="height:3px;background-color:{{ACCENT_BORDER}};font-size:0;line-height:0;">&nbsp;</td>
                          </tr>
                          <tr>
                            <td style="padding:26px 28px 22px 28px;">
                              <div style="font-size:24px;font-weight:700;letter-spacing:-0.02em;color:#0f172a;line-height:1.2;">{{TICKER}}</div>
                              <div style="font-size:14px;color:#64748b;margin-top:4px;">{{COMPANY}}</div>

                              <p style="margin:18px 0 0 0;font-size:14px;line-height:1.6;color:#334155;">
                                Hello <span style="font-weight:600;color:#0f172a;">{{USER_NAME}}</span>,<br/>
                                {{MESSAGE}}
                              </p>

                              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="margin-top:20px;background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;">
                                <tr>
                                  <td width="50%" style="padding:16px 18px;border-right:1px solid #e2e8f0;vertical-align:top;">
                                    <div style="font-size:11px;font-weight:600;text-transform:uppercase;letter-spacing:0.06em;color:#64748b;">Current Price</div>
                                    <div style="font-size:20px;font-weight:700;color:#0f172a;margin-top:6px;font-variant-numeric:tabular-nums;">{{CURRENT_PRICE}}</div>
                                  </td>
                                  <td width="50%" style="padding:16px 18px;vertical-align:top;">
                                    <div style="font-size:11px;font-weight:600;text-transform:uppercase;letter-spacing:0.06em;color:#64748b;">Net Gain / Loss</div>
                                    <div style="font-size:20px;font-weight:700;color:{{GAIN_COLOR}};margin-top:6px;font-variant-numeric:tabular-nums;">{{GAIN_AMOUNT}}</div>
                                    <div style="font-size:12px;font-weight:600;color:{{GAIN_COLOR}};margin-top:2px;font-variant-numeric:tabular-nums;">{{GAIN_PCT}}</div>
                                  </td>
                                </tr>
                              </table>

                              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="margin-top:20px;border-collapse:collapse;">
                                <tr>
                                  <td style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;color:#64748b;">Quantity Held</td>
                                  <td align="right" style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;font-weight:600;color:#0f172a;font-variant-numeric:tabular-nums;">{{QTY}} shares</td>
                                </tr>
                                <tr>
                                  <td style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;color:#64748b;">Average Buy Price</td>
                                  <td align="right" style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;font-weight:600;color:#0f172a;font-variant-numeric:tabular-nums;">{{BUY_PRICE}}</td>
                                </tr>
                                <tr>
                                  <td style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;color:#64748b;">Current Valuation</td>
                                  <td align="right" style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;font-weight:600;color:#0f172a;font-variant-numeric:tabular-nums;">{{VALUATION}}</td>
                                </tr>
                                <tr>
                                  <td style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;color:#64748b;">Configured Threshold</td>
                                  <td align="right" style="padding:11px 0;border-bottom:1px solid #f1f5f9;font-size:13px;font-weight:600;color:#0f172a;font-variant-numeric:tabular-nums;">{{THRESHOLD_PCT}} (Target {{TARGET_PRICE}})</td>
                                </tr>
                                <tr>
                                  <td style="padding:11px 0;font-size:13px;color:#64748b;">Triggered At</td>
                                  <td align="right" style="padding:11px 0;font-size:13px;font-weight:500;color:#475569;">{{TRIGGERED_AT}}</td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f8fafc;border-top:1px solid #f1f5f9;padding:16px 28px;">
                              <div style="font-size:12px;line-height:1.5;color:#64748b;">
                                Real-time threshold notification from <strong style="color:#334155;">Market Alert Service</strong>. Informational update only.
                              </div>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """
                .replace("{{FONT_STACK}}", fontStack)
                .replace("{{PREHEADER}}", preheader)
                .replace("{{BADGE_BG}}", badgeBg)
                .replace("{{BADGE_TEXT}}", badgeText)
                .replace("{{BADGE_LABEL}}", badgeLabel)
                .replace("{{ACCENT_BORDER}}", accentBorder)
                .replace("{{TICKER}}", ticker)
                .replace("{{COMPANY}}", company)
                .replace("{{USER_NAME}}", userName)
                .replace("{{MESSAGE}}", message)
                .replace("{{CURRENT_PRICE}}", currentPrice)
                .replace("{{GAIN_COLOR}}", gainColor)
                .replace("{{GAIN_AMOUNT}}", gainAmount)
                .replace("{{GAIN_PCT}}", gainPct)
                .replace("{{QTY}}", qty)
                .replace("{{BUY_PRICE}}", buyPrice)
                .replace("{{VALUATION}}", valuation)
                .replace("{{THRESHOLD_PCT}}", thresholdPct)
                .replace("{{TARGET_PRICE}}", targetPrice)
                .replace("{{TRIGGERED_AT}}", triggeredAt);
    }

    private String formatInr(BigDecimal amount) {
        return amount != null ? "&#8377;" + esc(formatDecimal(amount)) : "N/A";
    }

    private String formatDecimal(BigDecimal amount) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return df.format(amount);
    }

    private String esc(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }
}
