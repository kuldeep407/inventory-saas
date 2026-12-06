package com.inventory.saas.email;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EmailDeliveryLogRepository extends JpaRepository<EmailDeliveryLog, UUID> {
    List<EmailDeliveryLog> findByCompanyIdAndOrderIdOrderByAttemptedAtDesc(UUID companyId, UUID orderId);
}
