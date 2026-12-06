package com.inventory.saas.purchaseorder.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class CreatePurchaseOrderRequest {

    @NotNull(message = "Supplier ID is required")
    private UUID supplierId;

    @NotNull(message = "Destination warehouse ID is required")
    private UUID warehouseId;

    private Instant orderDate;
    private Instant expectedDelivery;
    private String paymentTerms;

    @DecimalMin(value = "0.0", inclusive = true, message = "Additional charges cannot be negative")
    private BigDecimal additionalCharges;

    private String notes;

    @NotEmpty(message = "Purchase order must contain at least one item")
    @Valid
    private List<PoItemRequest> items;

    @Data
    public static class PoItemRequest {
        @NotNull(message = "Product ID is required")
        private UUID productId;

        @NotNull(message = "Ordered quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        private Integer orderedQuantity;

        @DecimalMin(value = "0.0", inclusive = true, message = "Unit cost cannot be negative")
        private BigDecimal unitCost;

        @DecimalMin(value = "0.0", inclusive = true, message = "Tax percentage cannot be negative")
        @DecimalMax(value = "100.0", inclusive = true, message = "Tax percentage cannot exceed 100")
        private BigDecimal taxPercent;
    }
}
