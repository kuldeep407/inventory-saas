package com.inventory.saas.auth.dto;

import com.inventory.saas.company.dto.CompanyDto;
import com.inventory.saas.user.dto.UserDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private String accessToken;
    private String refreshToken;
    @Builder.Default
    private String tokenType = "Bearer";
    private UserDto user;
    private CompanyDto company;
    private List<CompanyDto> availableCompanies;
}

