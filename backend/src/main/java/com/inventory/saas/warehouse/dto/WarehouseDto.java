package com.inventory.saas.warehouse.dto;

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
public class WarehouseDto {
    private UUID id;
    private String name;
    private String code;
    private String address;
    private String city;
    private String country;
    private String managerName;
    private Integer capacity;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
    private long totalProducts;
    private long totalStockUnits;
}

