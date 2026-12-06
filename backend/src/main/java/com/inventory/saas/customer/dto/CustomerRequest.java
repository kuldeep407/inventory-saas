package com.inventory.saas.customer.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CustomerRequest {

    @NotBlank(message = "Customer name is required")
    private String name;

    private String email;
    private String phone;
    private String address;
    private String city;
    private String country;
}

