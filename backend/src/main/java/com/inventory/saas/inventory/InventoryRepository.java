package com.inventory.saas.inventory;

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
public interface InventoryRepository extends JpaRepository<Inventory, UUID> {

    Optional<Inventory> findByCompanyIdAndProductIdAndWarehouseId(UUID companyId, UUID productId, UUID warehouseId);

    @Query("SELECT i FROM Inventory i " +
            "JOIN FETCH i.product p " +
            "JOIN FETCH i.warehouse w " +
            "WHERE i.company.id = :companyId " +
            "AND (:warehouseId IS NULL OR w.id = :warehouseId) " +
            "AND (:productId IS NULL OR p.id = :productId)")
    Page<Inventory> findInventories(
            @Param("companyId") UUID companyId,
            @Param("warehouseId") UUID warehouseId,
            @Param("productId") UUID productId,
            Pageable pageable);

    @Query("SELECT i FROM Inventory i " +
            "JOIN FETCH i.warehouse " +
            "WHERE i.company.id = :companyId AND i.product.id = :productId")
    List<Inventory> findByCompanyIdAndProductId(@Param("companyId") UUID companyId, @Param("productId") UUID productId);

    @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM Inventory i WHERE i.company.id = :companyId AND i.product.id = :productId")
    Integer getTotalStockByProductId(@Param("companyId") UUID companyId, @Param("productId") UUID productId);

    @Query("SELECT COALESCE(SUM(i.reservedQuantity), 0) FROM Inventory i WHERE i.company.id = :companyId AND i.product.id = :productId")
    Integer getTotalReservedByProductId(@Param("companyId") UUID companyId, @Param("productId") UUID productId);

    @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM Inventory i WHERE i.company.id = :companyId")
    Long getTotalStockUnitsByCompanyId(@Param("companyId") UUID companyId);

    @Query("SELECT i FROM Inventory i " +
            "JOIN FETCH i.product p " +
            "LEFT JOIN FETCH p.category " +
            "JOIN FETCH i.warehouse w " +
            "WHERE i.company.id = :companyId " +
            "ORDER BY p.name ASC, w.name ASC")
    List<Inventory> findAllByCompanyIdWithDetails(@Param("companyId") UUID companyId);

    @Query("SELECT i FROM Inventory i " +
            "JOIN FETCH i.product p " +
            "JOIN FETCH i.warehouse w " +
            "WHERE i.company.id = :companyId AND i.quantity <= p.minStockLevel")
    List<Inventory> findLowStockInventories(@Param("companyId") UUID companyId);
}

