package com.inventory.saas.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryMovementDto {
    private UUID id;
    private UUID productId;
    private String productName;
    private String productSku;

    private UUID warehouseId;
    private String warehouseName;
    private String warehouseCode;

    private String movementType;
    private Integer quantity;
    private Integer previousStock;
    private Integer newStock;
    private String referenceId;
    private String notes;

    private UUID performedById;
    private String performedByName;
    private Instant createdAt;
}

