package com.inventory.saas.purchaseorder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PurchaseOrderReceiptRepository extends JpaRepository<PurchaseOrderReceipt, UUID> {
    List<PurchaseOrderReceipt> findByCompanyIdAndPurchaseOrderIdOrderByCreatedAtDesc(UUID companyId, UUID purchaseOrderId);
}
