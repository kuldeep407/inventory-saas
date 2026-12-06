package com.inventory.saas.payment.dto;

import lombok.Data;

@Data
public class GeneratePaymentLinkRequest {
    private boolean sendEmail = true;
    private String callbackUrl;
}
