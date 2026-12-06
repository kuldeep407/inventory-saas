package com.inventory.saas.order.dto;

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
public class OrderDto {
    private UUID id;
    private String orderNumber;
    private String status;
    private String paymentStatus;

    private UUID customerId;
    private String customerName;
    private String customerEmail;
    private String customerPhone;

    private UUID warehouseId;
    private String warehouseName;
    private String warehouseCode;

    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal remainingAmount;
    private Instant lastPaymentAt;

    private String shippingAddress;
    private String notes;

    private UUID createdById;
    private String createdByName;

    private List<OrderItemDto> items;

    private Instant createdAt;
    private Instant updatedAt;
}

