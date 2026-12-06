package com.inventory.saas.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ManualPaymentAdjustmentRequest {

    @NotBlank(message = "Adjustment type is required (PAYMENT or REFUND)")
    private String adjustmentType;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", inclusive = true, message = "Amount must be greater than zero")
    private BigDecimal amount;

    @NotBlank(message = "Payment method / reference is required")
    private String method;

    private String referenceNumber;

    @NotBlank(message = "Reason is required for audit compliance")
    private String reason;
}
