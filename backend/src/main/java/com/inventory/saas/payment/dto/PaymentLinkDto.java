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
public class PaymentLinkDto {
    private UUID id;
    private String razorpayLinkId;
    private String shortUrl;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String customerName;
    private String customerEmail;
    private String customerPhone;
    private Instant expiresAt;
    private Instant createdAt;
}
