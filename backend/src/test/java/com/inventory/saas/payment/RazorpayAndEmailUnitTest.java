package com.inventory.saas.payment;

import com.inventory.saas.company.Company;
import com.inventory.saas.customer.Customer;
import com.inventory.saas.email.EmailDeliveryLog;
import com.inventory.saas.email.EmailDeliveryLogRepository;
import com.inventory.saas.email.EmailService;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.order.Order;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RazorpayAndEmailUnitTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private EmailDeliveryLogRepository emailLogRepository;

    @Test
    void razorpaySdkGateway_ValidatesConfigurationAndRejectsNonInrCurrency() {
        RazorpaySdkGateway gateway = new RazorpaySdkGateway();
        assertThat(gateway.isConfigured()).isFalse();

        ReflectionTestUtils.setField(gateway, "keyId", "rzp_test_unit_key");
        ReflectionTestUtils.setField(gateway, "keySecret", "rzp_test_unit_secret");
        assertThat(gateway.isConfigured()).isTrue();

        RazorpayGateway.CreateLinkCommand usdCommand = new RazorpayGateway.CreateLinkCommand(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "ORD-2026-1000",
                new BigDecimal("500.00"),
                "USD",
                "Rachit",
                "rachit@gmail.com",
                "+919999999999",
                "Test payment",
                "http://localhost:3000/payment-return"
        );

        assertThatThrownBy(() -> gateway.createPaymentLink(usdCommand))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("INR");
    }

    @Test
    void sendPaymentLinkEmail_SendsFormattedInrEmailAndLogsDelivery() {
        EmailService emailService = new EmailService(mailSender, emailLogRepository);
        ReflectionTestUtils.setField(emailService, "mailUsername", "merchant@gmail.com");
        ReflectionTestUtils.setField(emailService, "mailPassword", "app-password-secret");

        MimeMessage mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        when(emailLogRepository.save(any(EmailDeliveryLog.class))).thenAnswer(inv -> inv.getArgument(0));

        Company company = Company.builder().name("Apex Retail").currency("INR").build();
        company.setId(UUID.randomUUID());
        Customer customer = Customer.builder().name("Rachit").email("rachit@gmail.com").build();
        Order order = Order.builder()
                .company(company)
                .customer(customer)
                .orderNumber("ORD-2026-1001")
                .totalAmount(new BigDecimal("100000.00"))
                .build();
        order.setId(UUID.randomUUID());

        RazorpayPaymentLink link = RazorpayPaymentLink.builder()
                .razorpayLinkId("plink_abc")
                .shortUrl("https://rzp.io/i/test123")
                .amount(new BigDecimal("100000.00"))
                .build();

        EmailDeliveryLog result = emailService.sendPaymentLinkEmail(
                order, link, BigDecimal.ZERO, new BigDecimal("100000.00"), null);

        verify(mailSender, times(1)).send(mimeMessage);
        ArgumentCaptor<EmailDeliveryLog> logCaptor = ArgumentCaptor.forClass(EmailDeliveryLog.class);
        verify(emailLogRepository).save(logCaptor.capture());

        assertThat(result.getStatus()).isEqualTo("SENT");
        assertThat(logCaptor.getValue().getRecipientEmail()).isEqualTo("rachit@gmail.com");
        assertThat(logCaptor.getValue().getSubject()).isEqualTo("Payment Request for Order #ORD-2026-1001");

        String html = emailService.buildPaymentEmailHtml(
                "Rachit", "ORD-2026-1001", new BigDecimal("100000.00"),
                BigDecimal.ZERO, new BigDecimal("100000.00"), "https://rzp.io/i/test123", "Apex Retail");
        assertThat(html).contains("Hello <strong>Rachit</strong>");
        assertThat(html).contains("ORD-2026-1001");
        assertThat(html).contains("https://rzp.io/i/test123");
        assertThat(html).contains("&#8377;1,00,000.00");
    }

    @Test
    void sendPaymentLinkEmail_LogsFailureWhenSmtpNotConfigured() {
        EmailService emailService = new EmailService(mailSender, emailLogRepository);
        ReflectionTestUtils.setField(emailService, "mailUsername", "");
        ReflectionTestUtils.setField(emailService, "mailPassword", "");
        when(emailLogRepository.save(any(EmailDeliveryLog.class))).thenAnswer(inv -> inv.getArgument(0));

        Company company = Company.builder().name("Apex Retail").currency("INR").build();
        Customer customer = Customer.builder().name("Rachit").email("rachit@gmail.com").build();
        Order order = Order.builder()
                .company(company)
                .customer(customer)
                .orderNumber("ORD-2026-1002")
                .totalAmount(new BigDecimal("528.00"))
                .build();
        RazorpayPaymentLink link = RazorpayPaymentLink.builder()
                .shortUrl("https://rzp.io/i/test456")
                .build();

        assertThatThrownBy(() -> emailService.sendPaymentLinkEmail(
                order, link, BigDecimal.ZERO, new BigDecimal("528.00"), null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("SMTP credentials");

        verify(emailLogRepository, times(1)).save(argThat(log -> "FAILED".equals(log.getStatus())));
    }
}
