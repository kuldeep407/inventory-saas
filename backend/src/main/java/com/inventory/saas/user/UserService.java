package com.inventory.saas.user;

import com.inventory.saas.audit.AuditLog;
import com.inventory.saas.audit.AuditLogRepository;
import com.inventory.saas.auth.RefreshTokenRepository;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyMembership;
import com.inventory.saas.company.CompanyMembershipRepository;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.user.dto.EmployeeDto;
import com.inventory.saas.user.dto.InviteEmployeeRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Set<Role> TENANT_ASSIGNABLE_ROLES = Set.of(
            Role.ADMIN,
            Role.EMPLOYEE
    );

    private final UserRepository userRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final CompanyRepository companyRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogRepository auditLogRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RoleAssignmentHistoryRepository roleAssignmentHistoryRepository;

    @Transactional(readOnly = true)
    public List<EmployeeDto> getCompanyMembers() {
        UUID companyId = TenantContext.getTenantId();
        assertTenantAdminAccess(companyId);
        return membershipRepository.findAllWithUserByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public EmployeeDto addEmployee(InviteEmployeeRequest request) {
        UUID companyId = TenantContext.getTenantId();
        User caller = assertTenantAdminAccess(companyId);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Role role = parseTenantAssignableRole(request.getRole());

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            user = User.builder()
                    .email(email)
                    .firstName(request.getFirstName().trim())
                    .lastName(request.getLastName().trim())
                    .phone(request.getPhone())
                    .passwordHash(passwordEncoder.encode("Password123!"))
                    .role(role)
                    .tokenVersion(1)
                    .isActive(true)
                    .build();
            user = userRepository.save(user);
        }

        if (membershipRepository.findByCompanyIdAndUserId(companyId, user.getId()).isPresent()) {
            throw new BadRequestException("User is already a member of this company");
        }

        CompanyMembership membership = CompanyMembership.builder()
                .company(company)
                .user(user)
                .role(role)
                .build();
        membership = membershipRepository.save(membership);

        roleAssignmentHistoryRepository.save(RoleAssignmentHistory.builder()
                .company(company)
                .targetUser(user)
                .changedByUser(caller)
                .previousRole(null)
                .newRole(role.name())
                .reason("Initial team member onboarding")
                .build());

        auditLogRepository.save(AuditLog.builder()
                .company(company)
                .user(caller)
                .action("EMPLOYEE_ADD")
                .module("USER")
                .entityId(user.getId().toString())
                .details(String.format("Added employee %s (%s) with role %s", user.getFullName(), user.getEmail(), role.name()))
                .build());

        return mapToDto(membership);
    }

    @Transactional
    public EmployeeDto updateRole(UUID membershipId, String newRoleStr) {
        return updateRole(membershipId, newRoleStr, null);
    }

    @Transactional
    public EmployeeDto updateRole(UUID membershipId, String newRoleStr, String reason) {
        UUID companyId = TenantContext.getTenantId();
        User caller = assertTenantAdminAccess(companyId);

        CompanyMembership membership = membershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));

        if (!membership.getCompany().getId().equals(companyId)) {
            throw new AccessDeniedException("Access denied across tenant boundaries");
        }

        User targetUser = membership.getUser();
        if (caller != null && targetUser.getId().equals(caller.getId())) {
            throw new BadRequestException("You cannot modify your own role");
        }

        Role previousRole = membership.getRole();
        Role newRole = parseTenantAssignableRole(newRoleStr);

        if (previousRole == Role.ADMIN && newRole != Role.ADMIN) {
            long adminCount = membershipRepository.countActiveByCompanyIdAndRole(companyId, Role.ADMIN);
            if (adminCount <= 1) {
                throw new BadRequestException("Cannot demote the last active ADMIN in this organization");
            }
        }

        if (previousRole != newRole) {
            membership.setRole(newRole);
            membership = membershipRepository.save(membership);

            targetUser.setRole(newRole);
            targetUser.setTokenVersion((targetUser.getTokenVersion() != null ? targetUser.getTokenVersion() : 1) + 1);
            userRepository.save(targetUser);
            refreshTokenRepository.revokeAllByUserId(targetUser.getId());

            roleAssignmentHistoryRepository.save(RoleAssignmentHistory.builder()
                    .company(membership.getCompany())
                    .targetUser(targetUser)
                    .changedByUser(caller)
                    .previousRole(previousRole.name())
                    .newRole(newRole.name())
                    .reason(StringUtils.hasText(reason) ? reason.trim() : "Role updated by Admin")
                    .build());

            auditLogRepository.save(AuditLog.builder()
                    .company(membership.getCompany())
                    .user(caller)
                    .action("EMPLOYEE_ROLE_UPDATE")
                    .module("USER")
                    .entityId(targetUser.getId().toString())
                    .details(String.format("Changed role for %s (%s) from %s to %s",
                            targetUser.getFullName(), targetUser.getEmail(), previousRole.name(), newRole.name()))
                    .build());
        }

        return mapToDto(membership);
    }

    @Transactional
    public void removeEmployee(UUID membershipId) {
        UUID companyId = TenantContext.getTenantId();
        User caller = assertTenantAdminAccess(companyId);

        CompanyMembership membership = membershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));

        if (!membership.getCompany().getId().equals(companyId)) {
            throw new AccessDeniedException("Access denied across tenant boundaries");
        }

        User targetUser = membership.getUser();
        if (caller != null && targetUser.getId().equals(caller.getId())) {
            throw new BadRequestException("You cannot remove your own account from the organization");
        }

        if (membership.getRole() == Role.ADMIN) {
            long adminCount = membershipRepository.countActiveByCompanyIdAndRole(companyId, Role.ADMIN);
            if (adminCount <= 1) {
                throw new BadRequestException("Cannot remove the last active ADMIN from this organization");
            }
        }

        targetUser.setTokenVersion((targetUser.getTokenVersion() != null ? targetUser.getTokenVersion() : 1) + 1);
        userRepository.save(targetUser);
        refreshTokenRepository.revokeAllByUserId(targetUser.getId());

        auditLogRepository.save(AuditLog.builder()
                .company(membership.getCompany())
                .user(caller)
                .action("EMPLOYEE_REMOVE")
                .module("USER")
                .entityId(targetUser.getId().toString())
                .details(String.format("Removed %s (%s) with role %s from organization",
                        targetUser.getFullName(), targetUser.getEmail(), membership.getRole().name()))
                .build());

        membershipRepository.delete(membership);
    }

    private User assertTenantAdminAccess(UUID companyId) {
        UUID callerId = TenantContext.getUserId();
        String callerRole = TenantContext.getUserRole();
        if (!"ADMIN".equals(callerRole)) {
            throw new AccessDeniedException("Only ADMIN can manage team members and roles");
        }
        if (callerId == null) {
            throw new AccessDeniedException("Authenticated user context is required");
        }
        User caller = userRepository.findById(callerId)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));

        CompanyMembership callerMembership = membershipRepository.findByCompanyIdAndUserId(companyId, callerId)
                .orElseThrow(() -> new AccessDeniedException("Caller is not a member of this company"));
        if (callerMembership.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only ADMIN can manage team roles");
        }
        return caller;
    }

    private Role parseTenantAssignableRole(String roleStr) {
        if (!StringUtils.hasText(roleStr)) {
            throw new BadRequestException("Role is required");
        }
        Role parsed;
        try {
            parsed = Role.valueOf(roleStr.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid role. Only ADMIN or EMPLOYEE are permitted.");
        }
        if (!TENANT_ASSIGNABLE_ROLES.contains(parsed)) {
            throw new BadRequestException("Role not allowed: " + parsed.name());
        }
        return parsed;
    }

    private EmployeeDto mapToDto(CompanyMembership m) {
        User u = m.getUser();
        return EmployeeDto.builder()
                .membershipId(m.getId())
                .userId(u.getId())
                .email(u.getEmail())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .fullName(u.getFullName())
                .phone(u.getPhone())
                .role(m.getRole().name())
                .active(u.getIsActive())
                .joinedAt(m.getCreatedAt())
                .build();
    }
}
