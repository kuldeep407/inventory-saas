package com.inventory.saas.inventory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {

    @Query("SELECT m FROM InventoryMovement m " +
            "JOIN FETCH m.product p " +
            "JOIN FETCH m.warehouse w " +
            "LEFT JOIN FETCH m.performedBy u " +
            "WHERE m.company.id = :companyId " +
            "AND (:productId IS NULL OR p.id = :productId) " +
            "AND (:warehouseId IS NULL OR w.id = :warehouseId) " +
            "AND (:type IS NULL OR m.movementType = :type)")
    Page<InventoryMovement> findMovements(
            @Param("companyId") UUID companyId,
            @Param("productId") UUID productId,
            @Param("warehouseId") UUID warehouseId,
            @Param("type") String type,
            Pageable pageable);

    @Query("SELECT m FROM InventoryMovement m " +
            "JOIN FETCH m.product p " +
            "JOIN FETCH m.warehouse w " +
            "LEFT JOIN FETCH m.performedBy u " +
            "WHERE m.company.id = :companyId " +
            "ORDER BY m.createdAt DESC")
    List<InventoryMovement> findRecentMovements(@Param("companyId") UUID companyId, Pageable pageable);
}

