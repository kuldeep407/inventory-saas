package com.inventory.saas.supplier;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SupplierRepository extends JpaRepository<Supplier, UUID> {
    Page<Supplier> findByCompanyId(UUID companyId, Pageable pageable);
    List<Supplier> findByCompanyId(UUID companyId);
    List<Supplier> findByCompanyIdAndStatus(UUID companyId, String status);
    Optional<Supplier> findByCompanyIdAndId(UUID companyId, UUID id);
    long countByCompanyId(UUID companyId);
}

