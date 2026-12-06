package com.inventory.saas.purchaseorder;

import com.inventory.saas.common.ApiResponse;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.purchaseorder.dto.CreatePurchaseOrderRequest;
import com.inventory.saas.purchaseorder.dto.PurchaseOrderDto;
import com.inventory.saas.purchaseorder.dto.ReceivePoItemsRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Purchase Orders", description = "Endpoints for managing procurement, supplier POs, approvals, and receiving stock")
@RestController
@RequestMapping("/api/purchase-orders")
@RequiredArgsConstructor
public class PurchaseOrderController {

    private final PurchaseOrderService poService;

    @Operation(summary = "Search and list purchase orders with pagination")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PurchaseOrderDto>>> getPurchaseOrders(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(ApiResponse.success(poService.getPurchaseOrders(query, status, pageable)));
    }

    @Operation(summary = "Get purchase order details including line items")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> getPurchaseOrderById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(poService.getPurchaseOrderById(id)));
    }

    @Operation(summary = "Create a new purchase order (saved as DRAFT, Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> createPurchaseOrder(
            @Valid @RequestBody CreatePurchaseOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Purchase order created successfully", poService.createPurchaseOrder(request)));
    }

    @Operation(summary = "Submit a draft purchase order for approval (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> submitForApproval(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Purchase order submitted for approval", poService.submitForApproval(id)));
    }

    @Operation(summary = "Approve a pending purchase order (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> approvePurchaseOrder(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Purchase order approved", poService.approvePurchaseOrder(id)));
    }

    @Operation(summary = "Reject a pending purchase order (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> rejectPurchaseOrder(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(ApiResponse.success("Purchase order rejected", poService.rejectPurchaseOrder(id, reason)));
    }

    @Operation(summary = "Cancel a purchase order (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> cancelPurchaseOrder(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Purchase order cancelled", poService.cancelPurchaseOrder(id)));
    }

    @Operation(summary = "Update purchase order status via workflow transitions (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> updateStatus(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body) {
        String status = body.get("status");
        String reason = body.get("reason");
        return ResponseEntity.ok(ApiResponse.success("Status updated", poService.updateStatus(id, status, reason)));
    }

    @Operation(summary = "Receive goods against an approved purchase order and update warehouse inventory")
    @PreAuthorize("hasAnyRole('ADMIN', 'EMPLOYEE')")
    @PostMapping("/{id}/receive")
    public ResponseEntity<ApiResponse<PurchaseOrderDto>> receiveItems(
            @PathVariable UUID id,
            @Valid @RequestBody ReceivePoItemsRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Goods received and inventory updated", poService.receiveItems(id, request)));
    }
}
