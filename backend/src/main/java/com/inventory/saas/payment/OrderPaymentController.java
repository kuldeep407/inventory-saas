package com.inventory.saas.payment;

import com.inventory.saas.common.ApiResponse;
import com.inventory.saas.payment.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Order Payments", description = "Endpoints for Razorpay INR payment links, email notifications, live Razorpay API status verification, and payment reconciliation")
@RestController
@RequestMapping("/api/orders/{orderId}")
@RequiredArgsConstructor
public class OrderPaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "Get full INR payment details, links, transactions, and email logs for an order")
    @PreAuthorize("hasAnyRole('ADMIN', 'EMPLOYEE')")
    @GetMapping("/payment-details")
    public ResponseEntity<ApiResponse<OrderPaymentDetailsDto>> getPaymentDetails(
            @PathVariable UUID orderId,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getOrderPaymentDetails(orderId, refresh)));
    }

    @Operation(summary = "Verify live Razorpay payment link status directly against Razorpay API (No webhook required)")
    @PreAuthorize("hasAnyRole('ADMIN', 'EMPLOYEE')")
    @PostMapping("/verify-payment-status")
    public ResponseEntity<ApiResponse<OrderPaymentDetailsDto>> verifyPaymentStatus(
            @PathVariable UUID orderId,
            @RequestBody(required = false) Map<String, String> body) {
        String linkId = body != null ? body.get("razorpayPaymentLinkId") : null;
        String paymentId = body != null ? body.get("razorpayPaymentId") : null;
        OrderPaymentDetailsDto details = paymentService.verifyOrderPaymentStatus(orderId, linkId, paymentId);
        return ResponseEntity.ok(ApiResponse.success(
                "Payment status synchronized with Razorpay (" + details.getPaymentStatus() + ")",
                details));
    }

    @Operation(summary = "Generate a Razorpay INR payment link and optionally email it to customer (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/payment-link")
    public ResponseEntity<ApiResponse<PaymentLinkActionResponse>> generatePaymentLink(
            @PathVariable UUID orderId,
            @RequestBody(required = false) GeneratePaymentLinkRequest request) {
        boolean sendEmail = request == null || request.isSendEmail();
        String callbackUrl = request != null ? request.getCallbackUrl() : null;
        PaymentLinkActionResponse res = paymentService.generatePaymentLink(orderId, sendEmail, callbackUrl);
        return ResponseEntity.ok(ApiResponse.success(res.getEmailMessage(), res));
    }

    @Operation(summary = "Resend active Razorpay payment link email to customer (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/resend-payment-email")
    public ResponseEntity<ApiResponse<PaymentLinkActionResponse>> resendPaymentEmail(@PathVariable UUID orderId) {
        PaymentLinkActionResponse res = paymentService.resendPaymentLinkEmail(orderId);
        return ResponseEntity.ok(ApiResponse.success(res.getEmailMessage(), res));
    }

    @Operation(summary = "Record a controlled manual payment or refund with audit trail in INR (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/payment-adjustment")
    public ResponseEntity<ApiResponse<OrderPaymentDetailsDto>> recordManualAdjustment(
            @PathVariable UUID orderId,
            @Valid @RequestBody ManualPaymentAdjustmentRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Payment adjustment recorded",
                paymentService.recordManualAdjustment(orderId, request)));
    }
}
