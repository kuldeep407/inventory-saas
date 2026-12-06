package com.inventory.saas.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class StockTransferRequest {

    @NotNull(message = "Product ID is required")
    private UUID productId;

    @NotNull(message = "Source warehouse ID is required")
    private UUID fromWarehouseId;

    @NotNull(message = "Destination warehouse ID is required")
    private UUID toWarehouseId;

    @NotNull(message = "Transfer quantity is required")
    @Min(value = 1, message = "Transfer quantity must be at least 1")
    private Integer quantity;

    private String notes;
}

