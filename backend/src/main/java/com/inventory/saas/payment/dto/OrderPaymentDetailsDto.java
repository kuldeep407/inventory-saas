package com.inventory.saas.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderPaymentDetailsDto {
    private UUID orderId;
    private String orderNumber;
    private String paymentStatus;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal remainingAmount;
    private String currency;
    private Instant lastPaymentAt;
    private String latestRazorpayPaymentId;
    private PaymentLinkDto activePaymentLink;
    private List<PaymentTransactionDto> transactions;
    private List<EmailDeliveryLogDto> emailLogs;
}
