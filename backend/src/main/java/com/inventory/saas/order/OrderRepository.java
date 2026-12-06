package com.inventory.saas.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {

    @Query("SELECT o FROM Order o " +
            "LEFT JOIN FETCH o.customer " +
            "LEFT JOIN FETCH o.warehouse " +
            "LEFT JOIN FETCH o.createdBy " +
            "WHERE o.company.id = :companyId AND o.id = :id")
    Optional<Order> findWithDetailsById(@Param("companyId") UUID companyId, @Param("id") UUID id);

    @Query("SELECT DISTINCT o FROM Order o " +
            "LEFT JOIN FETCH o.customer " +
            "LEFT JOIN FETCH o.warehouse " +
            "LEFT JOIN FETCH o.items i " +
            "LEFT JOIN FETCH i.product " +
            "WHERE o.company.id = :companyId AND o.id = :id")
    Optional<Order> findWithItemsById(@Param("companyId") UUID companyId, @Param("id") UUID id);

    @Query("SELECT o FROM Order o " +
            "LEFT JOIN FETCH o.customer c " +
            "LEFT JOIN FETCH o.warehouse w " +
            "WHERE o.company.id = :companyId " +
            "AND (:query IS NULL OR :query = '' OR LOWER(o.orderNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%'))) " +
            "AND (:status IS NULL OR o.status = :status) " +
            "AND (:paymentStatus IS NULL OR o.paymentStatus = :paymentStatus)")
    Page<Order> searchOrders(
            @Param("companyId") UUID companyId,
            @Param("query") String query,
            @Param("status") String status,
            @Param("paymentStatus") String paymentStatus,
            Pageable pageable);

    @Query("SELECT o FROM Order o " +
            "LEFT JOIN FETCH o.customer " +
            "LEFT JOIN FETCH o.warehouse " +
            "WHERE o.company.id = :companyId " +
            "ORDER BY o.createdAt DESC")
    List<Order> findRecentOrders(@Param("companyId") UUID companyId, Pageable pageable);

    @Query("SELECT o FROM Order o " +
            "LEFT JOIN FETCH o.customer " +
            "LEFT JOIN FETCH o.warehouse " +
            "WHERE o.company.id = :companyId " +
            "ORDER BY o.createdAt DESC")
    List<Order> findAllByCompanyIdWithDetails(@Param("companyId") UUID companyId);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.company.id = :companyId AND o.status != 'CANCELLED'")
    BigDecimal getTotalRevenueByCompanyId(@Param("companyId") UUID companyId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.company.id = :companyId AND o.status != 'CANCELLED'")
    long countCompletedOrders(@Param("companyId") UUID companyId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.company.id = :companyId AND o.status = 'PENDING'")
    long countPendingOrders(@Param("companyId") UUID companyId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.company.id = :companyId")
    long countByCompanyId(UUID companyId);

    @Query("SELECT o FROM Order o WHERE o.company.id = :companyId AND o.createdAt >= :since AND o.status != 'CANCELLED'")
    List<Order> findOrdersSince(@Param("companyId") UUID companyId, @Param("since") Instant since);

    @Query("SELECT YEAR(o.createdAt), MONTH(o.createdAt), COALESCE(SUM(o.totalAmount), 0), COUNT(o) " +
            "FROM Order o " +
            "WHERE o.company.id = :companyId AND o.createdAt >= :since AND o.status != 'CANCELLED' " +
            "GROUP BY YEAR(o.createdAt), MONTH(o.createdAt) " +
            "ORDER BY YEAR(o.createdAt) ASC, MONTH(o.createdAt) ASC")
    List<Object[]> aggregateMonthlySalesTrends(@Param("companyId") UUID companyId, @Param("since") Instant since);

    @Query("SELECT YEAR(o.createdAt), COALESCE(SUM(o.totalAmount), 0), COUNT(o) " +
            "FROM Order o " +
            "WHERE o.company.id = :companyId AND o.createdAt >= :since AND o.status != 'CANCELLED' " +
            "GROUP BY YEAR(o.createdAt) " +
            "ORDER BY YEAR(o.createdAt) ASC")
    List<Object[]> aggregateYearlySalesTrends(@Param("companyId") UUID companyId, @Param("since") Instant since);
}

