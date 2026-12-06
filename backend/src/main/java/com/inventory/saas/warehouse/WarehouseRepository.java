package com.inventory.saas.warehouse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WarehouseRepository extends JpaRepository<Warehouse, UUID> {
    Page<Warehouse> findByCompanyId(UUID companyId, Pageable pageable);
    List<Warehouse> findByCompanyId(UUID companyId);
    List<Warehouse> findByCompanyIdAndStatus(UUID companyId, String status);
    Optional<Warehouse> findByCompanyIdAndId(UUID companyId, UUID id);
    boolean existsByCompanyIdAndCode(UUID companyId, String code);
    long countByCompanyId(UUID companyId);
}

