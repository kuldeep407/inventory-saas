package com.inventory.saas.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    @Query("SELECT a FROM AuditLog a " +
            "LEFT JOIN FETCH a.user u " +
            "WHERE a.company.id = :companyId " +
            "AND (:module IS NULL OR a.module = :module) " +
            "AND (:action IS NULL OR a.action = :action)")
    Page<AuditLog> findAuditLogs(
            @Param("companyId") UUID companyId,
            @Param("module") String module,
            @Param("action") String action,
            Pageable pageable);
}

