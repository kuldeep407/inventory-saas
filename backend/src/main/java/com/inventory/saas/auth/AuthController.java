package com.inventory.saas.auth;

import com.inventory.saas.auth.dto.AuthResponse;
import com.inventory.saas.auth.dto.LoginRequest;
import com.inventory.saas.auth.dto.RefreshTokenRequest;
import com.inventory.saas.auth.dto.RegisterRequest;
import com.inventory.saas.common.ApiResponse;
import com.inventory.saas.user.dto.UserDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Authentication", description = "Endpoints for authentication, registration and tenant switching")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Authenticate user with email and password")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @Operation(summary = "Register a new tenant company and admin account")
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.ok(ApiResponse.success("Organization and account created successfully", response));
    }

    @Operation(summary = "Refresh an access token using a refresh token")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @Operation(summary = "Switch active tenant workspace")
    @PostMapping("/switch-company/{companyId}")
    public ResponseEntity<ApiResponse<AuthResponse>> switchCompany(@PathVariable UUID companyId) {
        AuthResponse response = authService.switchCompany(companyId);
        return ResponseEntity.ok(ApiResponse.success("Switched organization context", response));
    }

    @Operation(summary = "Get current authenticated user profile and active tenant")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser() {
        UserDto user = authService.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.success(user));
    }
}

