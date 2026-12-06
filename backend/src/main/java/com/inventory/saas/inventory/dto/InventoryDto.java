package com.inventory.saas.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryDto {
    private UUID id;
    private UUID productId;
    private String productName;
    private String productSku;
    private String productBrand;
    private String productCategory;
    private BigDecimal productSellingPrice;
    private Integer minStockLevel;

    private UUID warehouseId;
    private String warehouseName;
    private String warehouseCode;

    private Integer quantity;
    private Integer reservedQuantity;
    private Integer availableQuantity;
    private boolean isLowStock;

    private Instant updatedAt;
}

