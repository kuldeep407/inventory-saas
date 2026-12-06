package com.inventory.saas.security;

import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.CompanyMembership;
import com.inventory.saas.company.CompanyMembershipRepository;
import com.inventory.saas.user.User;
import com.inventory.saas.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;
    private final UserRepository userRepository;
    private final CompanyMembershipRepository membershipRepository;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && tokenProvider.validateToken(jwt)) {
                UUID userId = tokenProvider.getUserIdFromToken(jwt);
                UUID companyId = tokenProvider.getCompanyIdFromToken(jwt);
                String role = tokenProvider.getRoleFromToken(jwt);
                String email = tokenProvider.getEmailFromToken(jwt);
                Integer tokenVersion = tokenProvider.getTokenVersionFromToken(jwt);

                Optional<User> userOpt = userRepository.findById(userId);
                if (userOpt.isPresent()) {
                    User user = userOpt.get();
                    if (!Boolean.TRUE.equals(user.getIsActive())) {
                        log.warn("Rejected token for inactive user: {}", userId);
                        filterChain.doFilter(request, response);
                        return;
                    }
                    if (tokenVersion != null && !tokenVersion.equals(user.getTokenVersion())) {
                        log.warn("Rejected stale token version {} for user {} (current: {})",
                                tokenVersion, userId, user.getTokenVersion());
                        filterChain.doFilter(request, response);
                        return;
                    }
                    if (companyId != null) {
                        Optional<CompanyMembership> membershipOpt =
                                membershipRepository.findByCompanyIdAndUserId(companyId, userId);
                        if (membershipOpt.isEmpty()) {
                            log.warn("Rejected token: user {} is no longer a member of company {}", userId, companyId);
                            filterChain.doFilter(request, response);
                            return;
                        }
                        role = membershipOpt.get().getRole().name();
                    }
                }

                // Set ThreadLocal Tenant Isolation Context
                TenantContext.setTenantId(companyId);
                TenantContext.setUserId(userId);
                TenantContext.setUserRole(role);
                TenantContext.setUserEmail(email);

                SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + (role != null ? role : "EMPLOYEE"));
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        email,
                        null,
                        Collections.singletonList(authority)
                );
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }

            filterChain.doFilter(request, response);
        } finally {
            // Always clean up thread local state
            TenantContext.clear();
        }
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}

