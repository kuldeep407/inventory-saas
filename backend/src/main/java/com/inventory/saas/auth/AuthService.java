package com.inventory.saas.auth;

import com.inventory.saas.auth.dto.AuthResponse;
import com.inventory.saas.auth.dto.LoginRequest;
import com.inventory.saas.auth.dto.RefreshTokenRequest;
import com.inventory.saas.auth.dto.RegisterRequest;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyMembership;
import com.inventory.saas.company.CompanyMembershipRepository;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.company.dto.CompanyDto;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.exception.UnauthorizedException;
import com.inventory.saas.security.JwtTokenProvider;
import com.inventory.saas.user.Role;
import com.inventory.saas.user.User;
import com.inventory.saas.user.UserRepository;
import com.inventory.saas.user.dto.UserDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Set<Role> SIGNUP_ALLOWED_ROLES = Set.of(
            Role.ADMIN,
            Role.EMPLOYEE
    );

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    @Value("${app.security.allow-admin-self-bootstrap:true}")
    private boolean allowAdminSelfBootstrap;

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail().trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        if (Boolean.FALSE.equals(user.getIsActive())) {
            throw new UnauthorizedException("User account is inactive. Please contact your administrator.");
        }

        List<CompanyMembership> memberships = membershipRepository.findAllWithCompanyByUserId(user.getId());
        if (memberships.isEmpty()) {
            throw new BadRequestException("User does not belong to any organization.");
        }

        CompanyMembership activeMembership;
        if (StringUtils.hasText(request.getCompanySlug())) {
            activeMembership = memberships.stream()
                    .filter(m -> m.getCompany().getSlug().equalsIgnoreCase(request.getCompanySlug().trim()))
                    .findFirst()
                    .orElse(memberships.get(0));
        } else {
            activeMembership = memberships.get(0);
        }

        return createAuthResponse(user, activeMembership, memberships);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email is already registered: " + email);
        }

        Role assignedRole = resolveSignupRole(request.getRole());

        String baseSlug = request.getCompanyName().trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");

        if (baseSlug.isEmpty()) {
            baseSlug = "org";
        }

        String slug = baseSlug;
        int counter = 1;
        while (companyRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + counter++;
        }

        Company company = Company.builder()
                .name(request.getCompanyName().trim())
                .slug(slug)
                .email(email)
                .phone(request.getPhone())
                .currency("INR")
                .taxRate(new BigDecimal("10.00"))
                .build();
        company = companyRepository.save(company);

        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .phone(request.getPhone())
                .role(assignedRole)
                .tokenVersion(1)
                .isActive(true)
                .build();
        user = userRepository.save(user);

        CompanyMembership membership = CompanyMembership.builder()
                .company(company)
                .user(user)
                .role(assignedRole)
                .build();
        membership = membershipRepository.save(membership);

        return createAuthResponse(user, membership, List.of(membership));
    }

    private Role resolveSignupRole(String requestedRole) {
        if (!StringUtils.hasText(requestedRole)) {
            return allowAdminSelfBootstrap ? Role.ADMIN : Role.EMPLOYEE;
        }
        Role parsed;
        try {
            parsed = Role.valueOf(requestedRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid role selected. Only ADMIN or EMPLOYEE are permitted.");
        }

        if (!SIGNUP_ALLOWED_ROLES.contains(parsed)) {
            throw new BadRequestException("Selected role is not permitted for signup: " + parsed.name());
        }
        if (parsed == Role.ADMIN && !allowAdminSelfBootstrap) {
            throw new BadRequestException("ADMIN self-registration is disabled by policy");
        }
        return parsed;
    }

    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        RefreshToken token = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (Boolean.TRUE.equals(token.getRevoked())) {
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        if (token.getExpiresAt().isBefore(Instant.now())) {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
            throw new UnauthorizedException("Refresh token has expired");
        }

        User user = token.getUser();
        List<CompanyMembership> memberships = membershipRepository.findAllWithCompanyByUserId(user.getId());
        if (memberships.isEmpty()) {
            throw new UnauthorizedException("User has no company memberships");
        }

        CompanyMembership activeMembership = memberships.get(0);
        return createAuthResponse(user, activeMembership, memberships);
    }

    @Transactional
    public AuthResponse switchCompany(UUID targetCompanyId) {
        UUID currentUserId = TenantContext.getUserId();
        if (currentUserId == null) {
            throw new UnauthorizedException("Unauthenticated request");
        }

        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<CompanyMembership> memberships = membershipRepository.findAllWithCompanyByUserId(user.getId());
        CompanyMembership targetMembership = memberships.stream()
                .filter(m -> m.getCompany().getId().equals(targetCompanyId))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("User does not have access to the selected company"));

        return createAuthResponse(user, targetMembership, memberships);
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser() {
        UUID currentUserId = TenantContext.getUserId();
        if (currentUserId == null) {
            throw new UnauthorizedException("Unauthenticated request");
        }

        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return UserDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .currentRole(TenantContext.getUserRole())
                .currentCompanyId(TenantContext.getTenantId())
                .build();
    }

    private AuthResponse createAuthResponse(User user, CompanyMembership activeMembership, List<CompanyMembership> allMemberships) {
        Company activeCompany = activeMembership.getCompany();

        String jwt = tokenProvider.generateToken(
                user.getId(),
                user.getEmail(),
                activeCompany.getId(),
                activeMembership.getRole().name(),
                user.getTokenVersion()
        );

        String refreshTokenStr = tokenProvider.generateRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(refreshTokenStr)
                .expiresAt(Instant.now().plusMillis(tokenProvider.getRefreshExpirationMs()))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        UserDto userDto = UserDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .currentRole(activeMembership.getRole().name())
                .currentCompanyId(activeCompany.getId())
                .build();

        CompanyDto activeCompanyDto = CompanyDto.builder()
                .id(activeCompany.getId())
                .name(activeCompany.getName())
                .slug(activeCompany.getSlug())
                .email(activeCompany.getEmail())
                .phone(activeCompany.getPhone())
                .currency(activeCompany.getCurrency())
                .taxRate(activeCompany.getTaxRate())
                .address(activeCompany.getAddress())
                .role(activeMembership.getRole().name())
                .build();

        List<CompanyDto> availableCompanies = allMemberships.stream()
                .map(m -> CompanyDto.builder()
                        .id(m.getCompany().getId())
                        .name(m.getCompany().getName())
                        .slug(m.getCompany().getSlug())
                        .email(m.getCompany().getEmail())
                        .phone(m.getCompany().getPhone())
                        .currency(m.getCompany().getCurrency())
                        .taxRate(m.getCompany().getTaxRate())
                        .address(m.getCompany().getAddress())
                        .role(m.getRole().name())
                        .build())
                .collect(Collectors.toList());

        return AuthResponse.builder()
                .accessToken(jwt)
                .refreshToken(refreshTokenStr)
                .tokenType("Bearer")
                .user(userDto)
                .company(activeCompanyDto)
                .availableCompanies(availableCompanies)
                .build();
    }
}

