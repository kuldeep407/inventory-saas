package com.inventory.saas.payment;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentSyncScheduler {

    private static final List<String> PENDING_LINK_STATUSES = List.of("CREATED", "PARTIALLY_PAID");

    private final RazorpayPaymentLinkRepository paymentLinkRepository;
    private final RazorpayGateway razorpayGateway;
    private final PaymentService paymentService;

    @Scheduled(fixedDelayString = "${app.razorpay.sync-interval-ms:60000}", initialDelayString = "${app.razorpay.sync-initial-delay-ms:30000}")
    public void pollPendingPaymentLinks() {
        if (!razorpayGateway.isConfigured()) {
            return;
        }
        List<RazorpayPaymentLink> pendingLinks = paymentLinkRepository.findPendingWithDetails(PENDING_LINK_STATUSES);
        for (RazorpayPaymentLink link : pendingLinks) {
            if (link.getOrder() == null || link.getCompany() == null) {
                continue;
            }
            if ("PAID".equalsIgnoreCase(link.getOrder().getPaymentStatus())
                    || "CANCELLED".equalsIgnoreCase(link.getOrder().getStatus())) {
                continue;
            }
            try {
                paymentService.syncPendingLinkById(
                        link.getCompany().getId(),
                        link.getOrder().getId(),
                        link.getRazorpayLinkId()
                );
            } catch (Exception ex) {
                log.debug("Scheduled Razorpay link sync skipped for {}: {}", link.getRazorpayLinkId(), ex.getMessage());
            }
        }
    }
}
