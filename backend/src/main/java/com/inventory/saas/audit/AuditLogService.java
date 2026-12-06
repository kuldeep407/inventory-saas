package com.inventory.saas.audit;

import com.inventory.saas.audit.dto.AuditLogDto;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> getAuditLogs(String module, String action, Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<AuditLog> page = auditLogRepository.findAuditLogs(companyId, module, action, pageable);
        List<AuditLogDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    private AuditLogDto mapToDto(AuditLog a) {
        return AuditLogDto.builder()
                .id(a.getId())
                .action(a.getAction())
                .module(a.getModule())
                .entityId(a.getEntityId())
                .details(a.getDetails())
                .userId(a.getUser() != null ? a.getUser().getId() : null)
                .userName(a.getUser() != null ? a.getUser().getFullName() : "System")
                .userEmail(a.getUser() != null ? a.getUser().getEmail() : null)
                .createdAt(a.getCreatedAt())
                .build();
    }
}

