package com.inventory.saas.product.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class ProductRequest {

    @NotBlank(message = "SKU is required")
    private String sku;

    private String barcode;

    @NotBlank(message = "Product name is required")
    private String name;

    private String description;
    private String brand;

    @NotNull(message = "Cost price is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "Cost price cannot be negative")
    private BigDecimal costPrice;

    @NotNull(message = "Selling price is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "Selling price cannot be negative")
    private BigDecimal sellingPrice;

    @DecimalMin(value = "0.0", inclusive = true, message = "Tax percentage cannot be negative")
    @DecimalMax(value = "100.0", inclusive = true, message = "Tax percentage cannot exceed 100")
    private BigDecimal taxPercent;
    private String unit;

    @Min(value = 0, message = "Available stock cannot be negative")
    private Integer availableStock;

    private String imageUrl;
    private String status;

    private UUID categoryId;
    private UUID supplierId;
}

