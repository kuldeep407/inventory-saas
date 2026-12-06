package com.inventory.saas.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
public class CreateOrderRequest {

    private UUID customerId;

    @NotNull(message = "Warehouse ID is required for fulfillment")
    private UUID warehouseId;

    private String shippingAddress;
    private String notes;
    private BigDecimal discountAmount;
    private String paymentStatus;

    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<OrderItemRequest> items;
}

