package com.inventory.saas.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class PublicVerifyPaymentLinkRequest {

    @NotNull(message = "orderId is required")
    private UUID orderId;

    @NotBlank(message = "razorpayPaymentLinkId is required")
    private String razorpayPaymentLinkId;

    private String razorpayPaymentId;
}
