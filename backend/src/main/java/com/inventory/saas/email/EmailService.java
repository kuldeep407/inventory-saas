package com.inventory.saas.email;

import com.inventory.saas.company.Company;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.order.Order;
import com.inventory.saas.payment.RazorpayPaymentLink;
import com.inventory.saas.user.User;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;
    private final EmailDeliveryLogRepository emailLogRepository;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Transactional
    public EmailDeliveryLog sendPaymentLinkEmail(
            Order order,
            RazorpayPaymentLink paymentLink,
            BigDecimal amountPaid,
            BigDecimal amountDue,
            User sender) {

        Company company = order.getCompany();
        String recipientEmail = order.getCustomer() != null ? order.getCustomer().getEmail() : paymentLink.getCustomerEmail();
        String customerName = order.getCustomer() != null ? order.getCustomer().getName() : "Valued Customer";

        if (!StringUtils.hasText(recipientEmail)) {
            throw new BadRequestException("Customer email address is required to send payment link email.");
        }

        String subject = "Payment Request for Order #" + order.getOrderNumber();
        String htmlBody = buildPaymentEmailHtml(
                customerName,
                order.getOrderNumber(),
                order.getTotalAmount(),
                amountPaid,
                amountDue,
                paymentLink.getShortUrl(),
                company.getName()
        );

        EmailDeliveryLog.EmailDeliveryLogBuilder logBuilder = EmailDeliveryLog.builder()
                .company(company)
                .order(order)
                .recipientEmail(recipientEmail.trim())
                .subject(subject)
                .emailType("PAYMENT_LINK")
                .sentBy(sender)
                .attemptedAt(Instant.now());

        if (!StringUtils.hasText(mailUsername) || !StringUtils.hasText(mailPassword)) {
            String errMsg = "Gmail SMTP credentials (GMAIL_USERNAME / GMAIL_APP_PASSWORD) are not configured.";
            EmailDeliveryLog failedLog = emailLogRepository.save(
                    logBuilder.status("FAILED").errorDetails(errMsg).build()
            );
            log.warn("Email delivery failed for order {}: SMTP credentials not configured", order.getOrderNumber());
            throw new BadRequestException(errMsg);
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(mailUsername);
            helper.setTo(recipientEmail.trim());
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);

            EmailDeliveryLog sentLog = emailLogRepository.save(
                    logBuilder.status("SENT").errorDetails(null).build()
            );
            log.info("Sent payment link email for order {} to {}", order.getOrderNumber(), recipientEmail);
            return sentLog;
        } catch (Exception ex) {
            String sanitizedError = ex.getMessage() != null ? ex.getMessage() : "SMTP delivery error";
            emailLogRepository.save(
                    logBuilder.status("FAILED").errorDetails(sanitizedError).build()
            );
            log.error("Failed to send payment link email for order {} to {}: {}",
                    order.getOrderNumber(), recipientEmail, sanitizedError);
            throw new BadRequestException("Failed to send payment email via Gmail SMTP: " + sanitizedError);
        }
    }

    public String buildPaymentEmailHtml(
            String customerName,
            String orderNumber,
            BigDecimal totalAmount,
            BigDecimal amountPaid,
            BigDecimal amountDue,
            String paymentUrl,
            String companyName) {

        String safeCustomer = escapeHtml(customerName);
        String safeOrderNumber = escapeHtml(orderNumber);
        String safeCompany = escapeHtml(companyName);
        String safeUrl = escapeHtml(paymentUrl);

        String totalStr = formatMoney(totalAmount);
        String paidStr = formatMoney(amountPaid);
        String dueStr = formatMoney(amountDue);

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Payment Request for Order #%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background-color:#f8fafc;padding:24px 12px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:580px;background-color:#ffffff;border:1px solid #e2e8f0;border-radius:16px;overflow:hidden;">
                          <tr>
                            <td style="background-color:#4f46e5;padding:24px 28px;color:#ffffff;">
                              <div style="font-size:12px;text-transform:uppercase;letter-spacing:1px;opacity:0.85;font-weight:700;">%s</div>
                              <h1 style="margin:6px 0 0;font-size:20px;font-weight:700;">Payment Request for Order #%s</h1>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:28px;font-size:14px;line-height:1.6;color:#334155;">
                              <p style="margin:0 0 14px;">Hello <strong>%s</strong>,</p>
                              <p style="margin:0 0 18px;">Your order <strong>#%s</strong> has been created successfully.</p>

                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background-color:#f8fafc;border:1px solid #e2e8f0;border-radius:12px;margin-bottom:20px;">
                                <tr>
                                  <td style="padding:12px 16px;font-size:13px;color:#64748b;border-bottom:1px solid #e2e8f0;">Order Amount</td>
                                  <td align="right" style="padding:12px 16px;font-size:13px;font-weight:700;color:#0f172a;border-bottom:1px solid #e2e8f0;">&#8377;%s</td>
                                </tr>
                                <tr>
                                  <td style="padding:12px 16px;font-size:13px;color:#64748b;border-bottom:1px solid #e2e8f0;">Amount Paid</td>
                                  <td align="right" style="padding:12px 16px;font-size:13px;font-weight:700;color:#059669;border-bottom:1px solid #e2e8f0;">&#8377;%s</td>
                                </tr>
                                <tr>
                                  <td style="padding:12px 16px;font-size:14px;font-weight:700;color:#0f172a;">Remaining Amount</td>
                                  <td align="right" style="padding:12px 16px;font-size:15px;font-weight:800;color:#4f46e5;">&#8377;%s</td>
                                </tr>
                              </table>

                              <p style="margin:0 0 18px;">Please use the secure Razorpay payment link below to complete your payment.</p>

                              <div style="text-align:center;margin:24px 0;">
                                <a href="%s" target="_blank" rel="noopener noreferrer" style="display:inline-block;background-color:#4f46e5;color:#ffffff;text-decoration:none;font-weight:700;font-size:14px;padding:13px 28px;border-radius:10px;">
                                  Pay &#8377;%s Securely
                                </a>
                              </div>

                              <p style="margin:0 0 14px;font-size:12px;color:#64748b;word-break:break-all;">
                                Payment Link: <a href="%s" style="color:#4f46e5;">%s</a>
                              </p>

                              <p style="margin:18px 0 0;">Once your payment is completed successfully, your order payment status will be updated automatically.</p>
                              <p style="margin:14px 0 0;">Thank you for your business.</p>
                              <p style="margin:14px 0 0;">Regards,<br><strong>%s</strong></p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                safeOrderNumber,
                safeCompany,
                safeOrderNumber,
                safeCustomer,
                safeOrderNumber,
                totalStr,
                paidStr,
                dueStr,
                safeUrl,
                dueStr,
                safeUrl,
                safeUrl,
                safeCompany
        );
    }

    private String formatMoney(BigDecimal val) {
        BigDecimal scaled = (val != null ? val : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        String plain = scaled.toPlainString();
        boolean negative = plain.startsWith("-");
        String unsigned = negative ? plain.substring(1) : plain;
        int dotIdx = unsigned.indexOf('.');
        String intPart = dotIdx >= 0 ? unsigned.substring(0, dotIdx) : unsigned;
        String decPart = dotIdx >= 0 ? unsigned.substring(dotIdx) : ".00";

        String formattedInt;
        if (intPart.length() <= 3) {
            formattedInt = intPart;
        } else {
            String lastThree = intPart.substring(intPart.length() - 3);
            String remaining = intPart.substring(0, intPart.length() - 3);
            StringBuilder grouped = new StringBuilder();
            for (int i = remaining.length(); i > 0; i -= 2) {
                int start = Math.max(0, i - 2);
                if (grouped.length() > 0) {
                    grouped.insert(0, ',');
                }
                grouped.insert(0, remaining.substring(start, i));
            }
            formattedInt = grouped + "," + lastThree;
        }
        return (negative ? "-" : "") + formattedInt + decPart;
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
