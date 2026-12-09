package com.inventory.saas.payment;

import com.inventory.saas.audit.AuditLog;
import com.inventory.saas.audit.AuditLogRepository;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.email.EmailDeliveryLog;
import com.inventory.saas.email.EmailDeliveryLogRepository;
import com.inventory.saas.email.EmailService;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.notification.Notification;
import com.inventory.saas.notification.NotificationRepository;
import com.inventory.saas.order.Order;
import com.inventory.saas.order.OrderRepository;
import com.inventory.saas.payment.dto.*;
import com.inventory.saas.user.User;
import com.inventory.saas.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final String BASE_CURRENCY = "INR";
    private static final List<String> ACTIVE_LINK_STATUSES = List.of("CREATED", "PARTIALLY_PAID");
    private static final Set<String> ADJUSTMENT_ROLES = Set.of("ADMIN");

    private final OrderRepository orderRepository;
    private final RazorpayPaymentLinkRepository paymentLinkRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final EmailDeliveryLogRepository emailLogRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final RazorpayGateway razorpayGateway;
    private final EmailService emailService;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Transactional(readOnly = true)
    public OrderPaymentDetailsDto getOrderPaymentDetails(UUID orderId) {
        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithDetailsById(companyId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));
        return buildOrderPaymentDetails(order);
    }

    @Transactional
    public OrderPaymentDetailsDto getOrderPaymentDetails(UUID orderId, boolean refresh) {
        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithDetailsById(companyId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));

        if (refresh
                && !"PAID".equalsIgnoreCase(order.getPaymentStatus())
                && !"CANCELLED".equalsIgnoreCase(order.getStatus())
                && razorpayGateway.isConfigured()) {
            boolean hasActiveLink = paymentLinkRepository
                    .findFirstByCompanyIdAndOrderIdAndStatusInOrderByCreatedAtDesc(companyId, orderId, ACTIVE_LINK_STATUSES)
                    .isPresent();
            if (hasActiveLink) {
                try {
                    return syncOrderWithGateway(companyId, orderId, null, null, getCurrentUserOrNull());
                } catch (Exception ex) {
                    log.warn("Auto-refresh payment status check failed for order {}: {}", orderId, ex.getMessage());
                }
            }
        }
        return buildOrderPaymentDetails(order);
    }

    @Transactional
    public PaymentLinkActionResponse generatePaymentLink(UUID orderId, boolean sendEmail, String requestedCallbackUrl) {
        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithDetailsById(companyId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));

        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new BadRequestException("Cannot generate a payment link for a cancelled order.");
        }

        BigDecimal netPaid = recalculateOrderPaymentState(order);
        BigDecimal remaining = computeRemainingAmount(order.getTotalAmount(), netPaid);

        if ("PAID".equalsIgnoreCase(order.getPaymentStatus()) || remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("This order is already fully paid.");
        }

        User user = getCurrentUserOrNull();
        Company company = order.getCompany();

        Optional<RazorpayPaymentLink> existingActive = paymentLinkRepository
                .findFirstByCompanyIdAndOrderIdAndStatusInOrderByCreatedAtDesc(companyId, order.getId(), ACTIVE_LINK_STATUSES);

        RazorpayPaymentLink activeLink;
        if (existingActive.isPresent()
                && existingActive.get().getAmount().compareTo(remaining) == 0
                && BASE_CURRENCY.equalsIgnoreCase(existingActive.get().getCurrency())
                && (existingActive.get().getExpiresAt() == null || existingActive.get().getExpiresAt().isAfter(Instant.now()))) {
            activeLink = existingActive.get();
        } else {
            String customerName = order.getCustomer() != null ? order.getCustomer().getName() : "Customer";
            String customerEmail = order.getCustomer() != null ? order.getCustomer().getEmail() : null;
            String customerPhone = order.getCustomer() != null ? order.getCustomer().getPhone() : null;
            String callbackUrl = resolveSafeCallbackUrl(requestedCallbackUrl, order.getId());

            RazorpayGateway.CreateLinkResult created = razorpayGateway.createPaymentLink(
                    new RazorpayGateway.CreateLinkCommand(
                            companyId,
                            order.getId(),
                            order.getOrderNumber(),
                            remaining,
                            BASE_CURRENCY,
                            customerName,
                            customerEmail,
                            customerPhone,
                            "Payment for Order #" + order.getOrderNumber(),
                            callbackUrl
                    )
            );

            activeLink = RazorpayPaymentLink.builder()
                    .company(company)
                    .order(order)
                    .razorpayLinkId(created.razorpayLinkId())
                    .shortUrl(created.shortUrl())
                    .amount(remaining)
                    .currency(BASE_CURRENCY)
                    .status(created.status())
                    .customerName(customerName)
                    .customerEmail(customerEmail)
                    .customerPhone(customerPhone)
                    .expiresAt(created.expiresAt())
                    .createdBy(user)
                    .build();
            activeLink = paymentLinkRepository.save(activeLink);

            notificationRepository.save(Notification.builder()
                    .company(company)
                    .title("Payment Link Generated: " + order.getOrderNumber())
                    .message(String.format("Razorpay INR payment link generated for %s (Due: ₹%s).",
                            order.getOrderNumber(), remaining.setScale(2, RoundingMode.HALF_UP).toPlainString()))
                    .type("PAYMENT_LINK")
                    .referenceId(order.getId().toString())
                    .build());

            auditLogRepository.save(AuditLog.builder()
                    .company(company)
                    .user(user)
                    .action("PAYMENT_LINK_CREATE")
                    .module("PAYMENT")
                    .entityId(order.getId().toString())
                    .details("Generated Razorpay INR payment link " + activeLink.getRazorpayLinkId()
                            + " for order " + order.getOrderNumber() + " amount INR " + remaining)
                    .build());
        }

        boolean emailSent = false;
        String emailMessage = "Payment link ready.";

        if (sendEmail) {
            if (order.getCustomer() == null || !StringUtils.hasText(order.getCustomer().getEmail())) {
                emailMessage = "Payment link generated, but customer email is not configured.";
            } else {
                try {
                    emailService.sendPaymentLinkEmail(order, activeLink, netPaid, remaining, user);
                    emailSent = true;
                    emailMessage = "Payment link generated and emailed to " + order.getCustomer().getEmail();
                } catch (BadRequestException ex) {
                    emailSent = false;
                    emailMessage = "Payment link generated, but email could not be sent: " + ex.getMessage();
                    log.warn("Payment link {} saved for order {}, but email delivery failed: {}",
                            activeLink.getRazorpayLinkId(), order.getOrderNumber(), ex.getMessage());
                }
            }
        }

        return PaymentLinkActionResponse.builder()
                .paymentLink(mapLinkDto(activeLink))
                .emailSent(emailSent)
                .emailMessage(emailMessage)
                .paymentDetails(buildOrderPaymentDetails(order))
                .build();
    }

    @Transactional
    public PaymentLinkActionResponse resendPaymentLinkEmail(UUID orderId) {
        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithDetailsById(companyId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));

        BigDecimal netPaid = recalculateOrderPaymentState(order);
        BigDecimal remaining = computeRemainingAmount(order.getTotalAmount(), netPaid);

        if ("PAID".equalsIgnoreCase(order.getPaymentStatus()) || remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("This order is already fully paid.");
        }

        if (order.getCustomer() == null || !StringUtils.hasText(order.getCustomer().getEmail())) {
            throw new BadRequestException("Customer does not have an email address configured.");
        }

        Optional<RazorpayPaymentLink> existingActive = paymentLinkRepository
                .findFirstByCompanyIdAndOrderIdAndStatusInOrderByCreatedAtDesc(companyId, order.getId(), ACTIVE_LINK_STATUSES);

        if (existingActive.isEmpty() || existingActive.get().getAmount().compareTo(remaining) != 0) {
            return generatePaymentLink(orderId, true, null);
        }

        User user = getCurrentUserOrNull();
        RazorpayPaymentLink link = existingActive.get();
        emailService.sendPaymentLinkEmail(order, link, netPaid, remaining, user);

        return PaymentLinkActionResponse.builder()
                .paymentLink(mapLinkDto(link))
                .emailSent(true)
                .emailMessage("Payment link email resent to " + order.getCustomer().getEmail())
                .paymentDetails(buildOrderPaymentDetails(order))
                .build();
    }

    /**
     * Verifies an order's payment status directly against Razorpay's authenticated server-side API
     * (without relying on webhooks).
     */
    @Transactional
    public OrderPaymentDetailsDto verifyOrderPaymentStatus(UUID orderId, String preferredLinkId, String hintedPaymentId) {
        UUID companyId = TenantContext.getTenantId();
        return syncOrderWithGateway(companyId, orderId, preferredLinkId, hintedPaymentId, getCurrentUserOrNull());
    }

    /**
     * Handles customer return redirect from Razorpay Payment Link without trusting frontend query parameters.
     * Queries Razorpay API directly for payment link & captured payment verification.
     */
    @Transactional
    public Map<String, Object> verifyPublicLinkCallback(PublicVerifyPaymentLinkRequest request) {
        RazorpayPaymentLink link = paymentLinkRepository.findByRazorpayLinkId(request.getRazorpayPaymentLinkId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Razorpay payment link not found."));

        if (link.getOrder() == null || !link.getOrder().getId().equals(request.getOrderId())) {
            throw new BadRequestException("Payment link does not match the specified order.");
        }

        OrderPaymentDetailsDto details = syncOrderWithGateway(
                link.getCompany().getId(),
                link.getOrder().getId(),
                link.getRazorpayLinkId(),
                request.getRazorpayPaymentId(),
                null
        );

        return Map.of(
                "orderId", details.getOrderId().toString(),
                "orderNumber", details.getOrderNumber(),
                "paymentStatus", details.getPaymentStatus(),
                "amountPaid", details.getAmountPaid(),
                "remainingAmount", details.getRemainingAmount(),
                "currency", details.getCurrency()
        );
    }

    @Transactional
    public void syncPendingLinkById(UUID companyId, UUID orderId, String razorpayLinkId) {
        syncOrderWithGateway(companyId, orderId, razorpayLinkId, null, null);
    }

    private OrderPaymentDetailsDto syncOrderWithGateway(
            UUID companyId,
            UUID orderId,
            String preferredLinkId,
            String hintedPaymentId,
            User actor) {

        Order order = orderRepository.findWithDetailsById(companyId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));

        RazorpayPaymentLink link;
        if (StringUtils.hasText(preferredLinkId)) {
            link = paymentLinkRepository.findByRazorpayLinkId(preferredLinkId.trim())
                    .filter(l -> l.getCompany().getId().equals(companyId) && l.getOrder().getId().equals(orderId))
                    .orElseThrow(() -> new ResourceNotFoundException("Payment link not found for this order."));
        } else {
            link = paymentLinkRepository
                    .findFirstByCompanyIdAndOrderIdAndStatusInOrderByCreatedAtDesc(companyId, orderId, ACTIVE_LINK_STATUSES)
                    .orElseGet(() -> {
                        List<RazorpayPaymentLink> allLinks = paymentLinkRepository
                                .findByCompanyIdAndOrderIdOrderByCreatedAtDesc(companyId, orderId);
                        return allLinks.isEmpty() ? null : allLinks.get(0);
                    });
        }

        if (link == null) {
            throw new BadRequestException("No Razorpay payment link has been generated for this order yet.");
        }

        RazorpayGateway.FetchLinkStatusResult remoteLink = razorpayGateway.fetchPaymentLinkStatus(link.getRazorpayLinkId());

        String remoteCurrency = StringUtils.hasText(remoteLink.currency())
                ? remoteLink.currency().trim().toUpperCase(Locale.ROOT)
                : BASE_CURRENCY;
        if (!BASE_CURRENCY.equals(remoteCurrency)) {
            throw new BadRequestException("Razorpay payment currency mismatch: expected INR, received " + remoteCurrency);
        }

        List<RazorpayGateway.FetchedPaymentResult> remotePayments = new ArrayList<>();
        if (remoteLink.payments() != null) {
            remotePayments.addAll(remoteLink.payments());
        }

        // If Razorpay redirected with a specific payment_id not yet reflected in the link array,
        // verify that payment directly via Razorpay Payments API when link status indicates payment activity.
        if (StringUtils.hasText(hintedPaymentId)
                && ("PAID".equalsIgnoreCase(remoteLink.status()) || "PARTIALLY_PAID".equalsIgnoreCase(remoteLink.status()))
                && remotePayments.stream().noneMatch(p -> hintedPaymentId.trim().equals(p.razorpayPaymentId()))) {
            RazorpayGateway.FetchedPaymentResult fetchedHint = razorpayGateway.fetchPayment(hintedPaymentId.trim());
            if (fetchedHint != null) {
                remotePayments.add(fetchedHint);
            }
        }

        BigDecimal totalAddedInr = BigDecimal.ZERO;
        List<String> newlyCapturedIds = new ArrayList<>();

        for (RazorpayGateway.FetchedPaymentResult payment : remotePayments) {
            if (payment == null || !StringUtils.hasText(payment.razorpayPaymentId())) {
                continue;
            }
            if (!"captured".equalsIgnoreCase(payment.status()) && !payment.captured()) {
                continue;
            }

            String payCurrency = StringUtils.hasText(payment.currency())
                    ? payment.currency().trim().toUpperCase(Locale.ROOT)
                    : BASE_CURRENCY;
            if (!BASE_CURRENCY.equals(payCurrency)) {
                throw new BadRequestException("Razorpay payment " + payment.razorpayPaymentId()
                        + " currency mismatch: expected INR, got " + payCurrency);
            }
            if (payment.amountSubunits() <= 0L) {
                throw new BadRequestException("Razorpay payment amount must be greater than zero paise.");
            }

            if (transactionRepository.existsByRazorpayPaymentId(payment.razorpayPaymentId())) {
                continue;
            }

            BigDecimal paidInr = BigDecimal.valueOf(payment.amountSubunits())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            PaymentTransaction tx = PaymentTransaction.builder()
                    .company(order.getCompany())
                    .order(order)
                    .paymentLink(link)
                    .razorpayPaymentId(payment.razorpayPaymentId())
                    .razorpayOrderId(payment.razorpayOrderId())
                    .provider("RAZORPAY")
                    .method(StringUtils.hasText(payment.method()) ? payment.method() : "razorpay_link")
                    .amount(paidInr)
                    .currency(BASE_CURRENCY)
                    .status("CAPTURED")
                    .notes("Verified via Razorpay Payment Link & Payments API")
                    .recordedBy(actor)
                    .paidAt(Instant.now())
                    .build();
            transactionRepository.save(tx);

            totalAddedInr = totalAddedInr.add(paidInr);
            newlyCapturedIds.add(payment.razorpayPaymentId());
        }

        // Only update local link status safely; never fabricate a PAID order without confirmed captured payment(s)
        if ("PAID".equalsIgnoreCase(remoteLink.status())
                && (!newlyCapturedIds.isEmpty() || !transactionRepository.findByCompanyIdAndOrderIdOrderByPaidAtDesc(companyId, orderId).isEmpty())) {
            link.setStatus("PAID");
        } else if (StringUtils.hasText(remoteLink.status())) {
            String upperStatus = remoteLink.status().toUpperCase(Locale.ROOT);
            if (!"PAID".equals(upperStatus) || !"UNPAID".equalsIgnoreCase(order.getPaymentStatus())) {
                link.setStatus(upperStatus);
            }
        }
        paymentLinkRepository.save(link);

        recalculateOrderPaymentState(order);
        orderRepository.save(order);

        if (!newlyCapturedIds.isEmpty()) {
            Company company = order.getCompany();
            String paymentSummary = String.join(", ", newlyCapturedIds);
            notificationRepository.save(Notification.builder()
                    .company(company)
                    .title("Payment Verified: " + order.getOrderNumber())
                    .message(String.format("Verified Razorpay payment(s) %s (₹%s) for order %s. Payment status: %s.",
                            paymentSummary, totalAddedInr.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                            order.getOrderNumber(), order.getPaymentStatus()))
                    .type("PAYMENT_RECEIVED")
                    .referenceId(order.getId().toString())
                    .build());

            auditLogRepository.save(AuditLog.builder()
                    .company(company)
                    .user(actor)
                    .action("PAYMENT_RAZORPAY_VERIFIED")
                    .module("PAYMENT")
                    .entityId(order.getId().toString())
                    .details(String.format("Verified Razorpay payment(s) %s (INR %s) for order %s via API. New status: %s",
                            paymentSummary, totalAddedInr, order.getOrderNumber(), order.getPaymentStatus()))
                    .build());
        }

        return buildOrderPaymentDetails(order);
    }

    @Transactional
    public OrderPaymentDetailsDto recordManualAdjustment(UUID orderId, ManualPaymentAdjustmentRequest request) {
        String callerRole = TenantContext.getUserRole();
        if (callerRole == null || !ADJUSTMENT_ROLES.contains(callerRole)) {
            throw new AccessDeniedException("Only ADMIN can record manual payment adjustments");
        }

        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithDetailsById(companyId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + orderId));

        String type = request.getAdjustmentType().trim().toUpperCase(Locale.ROOT);
        if (!"PAYMENT".equals(type) && !"REFUND".equals(type)) {
            throw new BadRequestException("Adjustment type must be PAYMENT or REFUND");
        }

        BigDecimal currentPaid = recalculateOrderPaymentState(order);
        BigDecimal remaining = computeRemainingAmount(order.getTotalAmount(), currentPaid);
        BigDecimal adjAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        if ("PAYMENT".equals(type) && adjAmount.compareTo(remaining) > 0) {
            throw new BadRequestException("Payment amount cannot exceed remaining balance of INR " + remaining);
        }
        if ("REFUND".equals(type) && adjAmount.compareTo(currentPaid) > 0) {
            throw new BadRequestException("Refund amount cannot exceed paid amount of INR " + currentPaid);
        }

        User user = getCurrentUserOrNull();
        String fullNotes = request.getReason().trim()
                + (StringUtils.hasText(request.getReferenceNumber()) ? " | Ref: " + request.getReferenceNumber().trim() : "");

        PaymentTransaction tx = PaymentTransaction.builder()
                .company(order.getCompany())
                .order(order)
                .provider("MANUAL")
                .method(request.getMethod().trim())
                .amount(adjAmount)
                .currency(BASE_CURRENCY)
                .status("PAYMENT".equals(type) ? "CAPTURED" : "REFUNDED")
                .notes(fullNotes)
                .recordedBy(user)
                .paidAt(Instant.now())
                .build();
        transactionRepository.save(tx);

        recalculateOrderPaymentState(order);
        orderRepository.save(order);

        auditLogRepository.save(AuditLog.builder()
                .company(order.getCompany())
                .user(user)
                .action("PAYMENT_MANUAL_" + type)
                .module("PAYMENT")
                .entityId(order.getId().toString())
                .details(String.format("Recorded manual %s of INR %s on order %s (%s). New status: %s",
                        type, adjAmount, order.getOrderNumber(), fullNotes, order.getPaymentStatus()))
                .build());

        return buildOrderPaymentDetails(order);
    }

    public BigDecimal recalculateOrderPaymentState(Order order) {
        List<PaymentTransaction> txs = transactionRepository.findByOrderIdOrderByPaidAtDesc(order.getId());
        BigDecimal captured = BigDecimal.ZERO;
        BigDecimal refunded = BigDecimal.ZERO;
        Instant latestPaidAt = order.getLastPaymentAt();

        for (PaymentTransaction tx : txs) {
            if ("CAPTURED".equalsIgnoreCase(tx.getStatus())) {
                captured = captured.add(tx.getAmount());
                if (latestPaidAt == null || (tx.getPaidAt() != null && tx.getPaidAt().isAfter(latestPaidAt))) {
                    latestPaidAt = tx.getPaidAt();
                }
            } else if ("REFUNDED".equalsIgnoreCase(tx.getStatus())) {
                refunded = refunded.add(tx.getAmount());
            }
        }

        if (txs.isEmpty() && "PAID".equalsIgnoreCase(order.getPaymentStatus())
                && order.getAmountPaid() != null && order.getAmountPaid().compareTo(BigDecimal.ZERO) > 0) {
            return order.getAmountPaid();
        }

        BigDecimal netPaid = captured.subtract(refunded).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        order.setAmountPaid(netPaid);
        order.setLastPaymentAt(latestPaidAt);

        BigDecimal total = order.getTotalAmount() != null ? order.getTotalAmount() : BigDecimal.ZERO;
        if (refunded.compareTo(BigDecimal.ZERO) > 0 && netPaid.compareTo(BigDecimal.ZERO) == 0) {
            order.setPaymentStatus("REFUNDED");
        } else if (netPaid.compareTo(total) >= 0 && total.compareTo(BigDecimal.ZERO) > 0) {
            order.setPaymentStatus("PAID");
        } else if (netPaid.compareTo(BigDecimal.ZERO) > 0) {
            order.setPaymentStatus("PARTIALLY_PAID");
        } else {
            order.setPaymentStatus("UNPAID");
        }
        return netPaid;
    }

    private BigDecimal computeRemainingAmount(BigDecimal totalAmount, BigDecimal netPaid) {
        BigDecimal total = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        BigDecimal paid = netPaid != null ? netPaid : BigDecimal.ZERO;
        return total.subtract(paid).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private String resolveSafeCallbackUrl(String requestedCallbackUrl, UUID orderId) {
        if (StringUtils.hasText(requestedCallbackUrl)
                && (requestedCallbackUrl.startsWith("http://") || requestedCallbackUrl.startsWith("https://"))) {
            return requestedCallbackUrl.trim();
        }
        String base = StringUtils.hasText(frontendUrl) ? frontendUrl.replaceAll("/+$", "") : "http://localhost:3000";
        return base + "/orders?orderId=" + orderId;
    }

    private OrderPaymentDetailsDto buildOrderPaymentDetails(Order order) {
        UUID companyId = order.getCompany().getId();
        BigDecimal netPaid = recalculateOrderPaymentState(order);
        BigDecimal remaining = computeRemainingAmount(order.getTotalAmount(), netPaid);

        List<RazorpayPaymentLink> links = paymentLinkRepository.findByCompanyIdAndOrderIdOrderByCreatedAtDesc(companyId, order.getId());
        RazorpayPaymentLink latestLink = links.isEmpty() ? null : links.get(0);

        List<PaymentTransaction> txs = transactionRepository.findByCompanyIdAndOrderIdOrderByPaidAtDesc(companyId, order.getId());
        String latestRzpPaymentId = txs.stream()
                .filter(tx -> StringUtils.hasText(tx.getRazorpayPaymentId()))
                .map(PaymentTransaction::getRazorpayPaymentId)
                .findFirst()
                .orElse(null);

        List<EmailDeliveryLog> emails = emailLogRepository.findByCompanyIdAndOrderIdOrderByAttemptedAtDesc(companyId, order.getId());

        return OrderPaymentDetailsDto.builder()
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .paymentStatus(order.getPaymentStatus())
                .totalAmount(order.getTotalAmount())
                .amountPaid(netPaid)
                .remainingAmount(remaining)
                .currency(BASE_CURRENCY)
                .lastPaymentAt(order.getLastPaymentAt())
                .latestRazorpayPaymentId(latestRzpPaymentId)
                .activePaymentLink(latestLink != null ? mapLinkDto(latestLink) : null)
                .transactions(txs.stream().map(this::mapTxDto).collect(Collectors.toList()))
                .emailLogs(emails.stream().map(this::mapEmailLogDto).collect(Collectors.toList()))
                .build();
    }

    private PaymentLinkDto mapLinkDto(RazorpayPaymentLink link) {
        return PaymentLinkDto.builder()
                .id(link.getId())
                .razorpayLinkId(link.getRazorpayLinkId())
                .shortUrl(link.getShortUrl())
                .amount(link.getAmount())
                .currency(BASE_CURRENCY)
                .status(link.getStatus())
                .customerName(link.getCustomerName())
                .customerEmail(link.getCustomerEmail())
                .customerPhone(link.getCustomerPhone())
                .expiresAt(link.getExpiresAt())
                .createdAt(link.getCreatedAt())
                .build();
    }

    private PaymentTransactionDto mapTxDto(PaymentTransaction tx) {
        return PaymentTransactionDto.builder()
                .id(tx.getId())
                .razorpayPaymentId(tx.getRazorpayPaymentId())
                .razorpayOrderId(tx.getRazorpayOrderId())
                .provider(tx.getProvider())
                .method(tx.getMethod())
                .amount(tx.getAmount())
                .currency(BASE_CURRENCY)
                .status(tx.getStatus())
                .notes(tx.getNotes())
                .recordedByName(tx.getRecordedBy() != null ? tx.getRecordedBy().getFullName() : null)
                .paidAt(tx.getPaidAt())
                .build();
    }

    private EmailDeliveryLogDto mapEmailLogDto(EmailDeliveryLog logItem) {
        return EmailDeliveryLogDto.builder()
                .id(logItem.getId())
                .recipientEmail(logItem.getRecipientEmail())
                .subject(logItem.getSubject())
                .emailType(logItem.getEmailType())
                .status(logItem.getStatus())
                .errorDetails(logItem.getErrorDetails())
                .attemptedAt(logItem.getAttemptedAt())
                .build();
    }

    private User getCurrentUserOrNull() {
        if (TenantContext.getUserId() != null) {
            return userRepository.findById(TenantContext.getUserId()).orElse(null);
        }
        return null;
    }
}
