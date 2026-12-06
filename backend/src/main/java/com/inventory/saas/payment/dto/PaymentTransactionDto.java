package com.inventory.saas.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentTransactionDto {
    private UUID id;
    private String razorpayPaymentId;
    private String razorpayOrderId;
    private String provider;
    private String method;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String notes;
    private String recordedByName;
    private Instant paidAt;
}
