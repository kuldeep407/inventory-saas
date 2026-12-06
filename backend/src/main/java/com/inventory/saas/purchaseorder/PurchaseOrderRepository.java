package com.inventory.saas.purchaseorder;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {

    @Query("SELECT DISTINCT po FROM PurchaseOrder po " +
            "LEFT JOIN FETCH po.supplier " +
            "LEFT JOIN FETCH po.warehouse " +
            "LEFT JOIN FETCH po.createdBy " +
            "LEFT JOIN FETCH po.submittedBy " +
            "LEFT JOIN FETCH po.approvedBy " +
            "LEFT JOIN FETCH po.rejectedBy " +
            "LEFT JOIN FETCH po.items i " +
            "LEFT JOIN FETCH i.product " +
            "WHERE po.company.id = :companyId AND po.id = :id")
    Optional<PurchaseOrder> findWithItemsById(@Param("companyId") UUID companyId, @Param("id") UUID id);

    @Query("SELECT po FROM PurchaseOrder po " +
            "LEFT JOIN FETCH po.supplier s " +
            "LEFT JOIN FETCH po.warehouse w " +
            "WHERE po.company.id = :companyId " +
            "AND (:query IS NULL OR :query = '' OR LOWER(po.poNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "AND (:status IS NULL OR po.status = :status)")
    Page<PurchaseOrder> searchPurchaseOrders(
            @Param("companyId") UUID companyId,
            @Param("query") String query,
            @Param("status") String status,
            Pageable pageable);

    @Query("SELECT COUNT(po) FROM PurchaseOrder po WHERE po.company.id = :companyId")
    long countByCompanyId(UUID companyId);
}

