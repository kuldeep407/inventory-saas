package com.inventory.saas.category;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CategoryRepository extends JpaRepository<Category, UUID> {
    Page<Category> findByCompanyId(UUID companyId, Pageable pageable);
    List<Category> findByCompanyId(UUID companyId);
    Optional<Category> findByCompanyIdAndId(UUID companyId, UUID id);
    boolean existsByCompanyIdAndSlug(UUID companyId, String slug);
    long countByCompanyId(UUID companyId);
}

