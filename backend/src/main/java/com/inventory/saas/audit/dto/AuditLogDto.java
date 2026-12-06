package com.inventory.saas.audit.dto;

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
public class AuditLogDto {
    private UUID id;
    private String action;
    private String module;
    private String entityId;
    private String details;
    private UUID userId;
    private String userName;
    private String userEmail;
    private Instant createdAt;
}

