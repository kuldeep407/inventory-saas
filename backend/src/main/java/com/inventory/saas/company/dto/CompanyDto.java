package com.inventory.saas.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDto {
    private UUID id;
    private String name;
    private String slug;
    private String email;
    private String phone;
    private String currency;
    private BigDecimal taxRate;
    private String address;
    private String role; // Role of user within this company
}

