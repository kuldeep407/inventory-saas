package com.inventory.saas.product;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {

    @Query("SELECT p FROM Product p " +
            "LEFT JOIN FETCH p.category " +
            "LEFT JOIN FETCH p.supplier " +
            "WHERE p.company.id = :companyId AND p.id = :id")
    Optional<Product> findWithDetailsById(@Param("companyId") UUID companyId, @Param("id") UUID id);

    @Query("SELECT p FROM Product p " +
            "LEFT JOIN FETCH p.category " +
            "LEFT JOIN FETCH p.supplier " +
            "WHERE p.company.id = :companyId " +
            "AND (:query IS NULL OR :query = '' OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(p.barcode) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "AND (:categoryId IS NULL OR p.category.id = :categoryId) " +
            "AND (:supplierId IS NULL OR p.supplier.id = :supplierId) " +
            "AND (:status IS NULL OR p.status = :status)")
    Page<Product> searchProducts(
            @Param("companyId") UUID companyId,
            @Param("query") String query,
            @Param("categoryId") UUID categoryId,
            @Param("supplierId") UUID supplierId,
            @Param("status") String status,
            Pageable pageable);

    List<Product> findByCompanyId(UUID companyId);

    boolean existsByCompanyIdAndSku(UUID companyId, String sku);

    long countByCompanyId(UUID companyId);
}

