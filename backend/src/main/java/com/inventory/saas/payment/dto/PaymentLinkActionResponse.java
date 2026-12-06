package com.inventory.saas.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentLinkActionResponse {
    private PaymentLinkDto paymentLink;
    private boolean emailSent;
    private String emailMessage;
    private OrderPaymentDetailsDto paymentDetails;
}
