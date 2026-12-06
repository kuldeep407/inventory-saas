package com.inventory.saas.product.dto;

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
public class ProductDto {
    private UUID id;
    private String sku;
    private String barcode;
    private String name;
    private String description;
    private String brand;
    private BigDecimal costPrice;
    private BigDecimal sellingPrice;
    private BigDecimal taxPercent;
    private String unit;
    private Integer minStockLevel;
    private String imageUrl;
    private String status;

    private UUID categoryId;
    private String categoryName;

    private UUID supplierId;
    private String supplierName;

    private int totalStock;
    private int reservedStock;
    private int availableStock;

    private Instant createdAt;
    private Instant updatedAt;
}

