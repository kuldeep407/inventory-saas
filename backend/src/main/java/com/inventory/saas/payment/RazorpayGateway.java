package com.inventory.saas.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface RazorpayGateway {

    boolean isConfigured();

    CreateLinkResult createPaymentLink(CreateLinkCommand command);

    FetchLinkStatusResult fetchPaymentLinkStatus(String razorpayLinkId);

    FetchedPaymentResult fetchPayment(String razorpayPaymentId);

    record CreateLinkCommand(
            UUID companyId,
            UUID orderId,
            String orderNumber,
            BigDecimal amount,
            String currency,
            String customerName,
            String customerEmail,
            String customerPhone,
            String description,
            String callbackUrl
    ) {}

    record CreateLinkResult(
            String razorpayLinkId,
            String shortUrl,
            String status,
            Instant expiresAt
    ) {}

    record FetchLinkStatusResult(
            String razorpayLinkId,
            String status,
            long amountSubunits,
            long amountPaidSubunits,
            String currency,
            List<FetchedPaymentResult> payments
    ) {}

    record FetchedPaymentResult(
            String razorpayPaymentId,
            String razorpayOrderId,
            String status,
            long amountSubunits,
            String currency,
            String method,
            boolean captured
    ) {}
}
