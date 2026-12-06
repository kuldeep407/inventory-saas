package com.inventory.saas.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RazorpayPaymentLinkRepository extends JpaRepository<RazorpayPaymentLink, UUID> {
    Optional<RazorpayPaymentLink> findByRazorpayLinkId(String razorpayLinkId);
    List<RazorpayPaymentLink> findByCompanyIdAndOrderIdOrderByCreatedAtDesc(UUID companyId, UUID orderId);
    Optional<RazorpayPaymentLink> findFirstByCompanyIdAndOrderIdAndStatusInOrderByCreatedAtDesc(
            UUID companyId, UUID orderId, List<String> statuses);

    @Query("SELECT l FROM RazorpayPaymentLink l JOIN FETCH l.company JOIN FETCH l.order WHERE l.status IN :statuses")
    List<RazorpayPaymentLink> findPendingWithDetails(@Param("statuses") List<String> statuses);
}
