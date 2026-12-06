package com.inventory.saas.payment;

import com.inventory.saas.common.ApiResponse;
import com.inventory.saas.payment.dto.PublicVerifyPaymentLinkRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Public Payment Verification", description = "Handles customer redirect callbacks after paying via Razorpay Payment Link without trusting frontend parameters alone")
@RestController
@RequestMapping("/api/public/payments")
@RequiredArgsConstructor
public class PublicPaymentCallbackController {

    private final PaymentService paymentService;

    @Operation(summary = "Verify a Razorpay Payment Link return callback by querying Razorpay API on the backend")
    @PostMapping("/verify-link")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyReturnedPaymentLink(
            @Valid @RequestBody PublicVerifyPaymentLinkRequest request) {
        Map<String, Object> result = paymentService.verifyPublicLinkCallback(request);
        return ResponseEntity.ok(ApiResponse.success(
                "Payment status verified directly with Razorpay",
                result));
    }
}
