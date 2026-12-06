package com.inventory.saas.purchaseorder;

import com.inventory.saas.audit.AuditLog;
import com.inventory.saas.audit.AuditLogRepository;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.inventory.Inventory;
import com.inventory.saas.inventory.InventoryMovement;
import com.inventory.saas.inventory.InventoryMovementRepository;
import com.inventory.saas.inventory.InventoryRepository;
import com.inventory.saas.notification.Notification;
import com.inventory.saas.notification.NotificationRepository;
import com.inventory.saas.product.Product;
import com.inventory.saas.product.ProductRepository;
import com.inventory.saas.purchaseorder.dto.*;
import com.inventory.saas.supplier.Supplier;
import com.inventory.saas.supplier.SupplierRepository;
import com.inventory.saas.user.User;
import com.inventory.saas.user.UserRepository;
import com.inventory.saas.warehouse.Warehouse;
import com.inventory.saas.warehouse.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseOrderService {

    private static final Set<String> APPROVER_ROLES = Set.of("ADMIN");

    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderReceiptRepository poReceiptRepository;
    private final SupplierRepository supplierRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public PageResponse<PurchaseOrderDto> getPurchaseOrders(
            String query, String status, Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<PurchaseOrder> page = poRepository.searchPurchaseOrders(companyId, query, status, pageable);
        List<PurchaseOrderDto> dtos = page.getContent().stream()
                .map(this::mapToSummaryDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public PurchaseOrderDto getPurchaseOrderById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        PurchaseOrder po = poRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase Order not found with ID: " + id));
        return mapToDetailDto(po);
    }

    @Transactional
    public PurchaseOrderDto createPurchaseOrder(CreatePurchaseOrderRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Supplier supplier = supplierRepository.findByCompanyIdAndId(companyId, request.getSupplierId())
                .orElseThrow(() -> new BadRequestException("Supplier not found"));

        Warehouse warehouse = warehouseRepository.findByCompanyIdAndId(companyId, request.getWarehouseId())
                .orElseThrow(() -> new BadRequestException("Warehouse not found"));

        User user = getCurrentUserOrNull();

        String poNumber = "PO-" + Year.now().getValue() + "-" + (1000 + (int) (Math.random() * 9000));
        BigDecimal additionalCharges = request.getAdditionalCharges() != null
                ? request.getAdditionalCharges().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        PurchaseOrder po = PurchaseOrder.builder()
                .company(company)
                .poNumber(poNumber)
                .supplier(supplier)
                .warehouse(warehouse)
                .status("DRAFT")
                .orderDate(request.getOrderDate() != null ? request.getOrderDate() : Instant.now())
                .expectedDelivery(request.getExpectedDelivery())
                .paymentTerms(StringUtils.hasText(request.getPaymentTerms())
                        ? request.getPaymentTerms().trim()
                        : supplier.getPaymentTerms())
                .additionalCharges(additionalCharges)
                .notes(request.getNotes())
                .createdBy(user)
                .build();

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        for (CreatePurchaseOrderRequest.PoItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findWithDetailsById(companyId, itemReq.getProductId())
                    .orElseThrow(() -> new BadRequestException("Product not found: " + itemReq.getProductId()));

            BigDecimal cost = itemReq.getUnitCost() != null ? itemReq.getUnitCost() : product.getCostPrice();
            BigDecimal taxPct = itemReq.getTaxPercent() != null
                    ? itemReq.getTaxPercent()
                    : (product.getTaxPercent() != null ? product.getTaxPercent() : BigDecimal.ZERO);

            BigDecimal lineSubtotal = cost.multiply(BigDecimal.valueOf(itemReq.getOrderedQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTax = lineSubtotal.multiply(taxPct)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = lineSubtotal.add(lineTax);

            subtotal = subtotal.add(lineSubtotal);
            totalTax = totalTax.add(lineTax);

            PurchaseOrderItem item = PurchaseOrderItem.builder()
                    .purchaseOrder(po)
                    .product(product)
                    .orderedQuantity(itemReq.getOrderedQuantity())
                    .receivedQuantity(0)
                    .unitCost(cost.setScale(2, RoundingMode.HALF_UP))
                    .taxPercent(taxPct.setScale(2, RoundingMode.HALF_UP))
                    .taxAmount(lineTax)
                    .subtotal(lineSubtotal)
                    .totalCost(lineTotal)
                    .build();
            po.addItem(item);
        }

        po.setSubtotal(subtotal);
        po.setTaxAmount(totalTax);
        po.setTotalAmount(subtotal.add(totalTax).add(additionalCharges));
        po = poRepository.save(po);

        auditLogRepository.save(AuditLog.builder()
                .company(company)
                .user(user)
                .action("PURCHASE_ORDER_CREATE")
                .module("PURCHASE_ORDER")
                .entityId(po.getId().toString())
                .details("Created PO " + po.getPoNumber() + " for " + supplier.getName() + " (Total: " + po.getTotalAmount() + ")")
                .build());

        return mapToDetailDto(po);
    }

    @Transactional
    public PurchaseOrderDto submitForApproval(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        PurchaseOrder po = poRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase Order not found with ID: " + id));

        if (!"DRAFT".equals(po.getStatus()) && !"REJECTED".equals(po.getStatus())) {
            throw new BadRequestException("Only DRAFT or REJECTED purchase orders can be submitted for approval. Current status: " + po.getStatus());
        }

        User user = getCurrentUserOrNull();
        po.setStatus("PENDING_APPROVAL");
        po.setSubmittedBy(user);
        po.setSubmittedAt(Instant.now());
        po.setRejectedBy(null);
        po.setRejectedAt(null);
        po.setRejectionReason(null);
        po = poRepository.save(po);

        notificationRepository.save(Notification.builder()
                .company(po.getCompany())
                .title("PO Pending Approval: " + po.getPoNumber())
                .message(String.format("Purchase Order %s for %s (%s) was submitted for approval.",
                        po.getPoNumber(), po.getSupplier().getName(), po.getTotalAmount()))
                .type("PURCHASE_ORDER")
                .referenceId(po.getId().toString())
                .build());

        auditLogRepository.save(AuditLog.builder()
                .company(po.getCompany())
                .user(user)
                .action("PURCHASE_ORDER_SUBMIT")
                .module("PURCHASE_ORDER")
                .entityId(po.getId().toString())
                .details("Submitted PO " + po.getPoNumber() + " for approval")
                .build());

        return mapToDetailDto(po);
    }

    @Transactional
    public PurchaseOrderDto approvePurchaseOrder(UUID id) {
        assertApproverRole();
        UUID companyId = TenantContext.getTenantId();
        PurchaseOrder po = poRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase Order not found with ID: " + id));

        if (!"PENDING_APPROVAL".equals(po.getStatus())) {
            throw new BadRequestException("Only PENDING_APPROVAL purchase orders can be approved. Current status: " + po.getStatus());
        }

        User approver = getCurrentUserOrNull();
        po.setStatus("APPROVED");
        po.setApprovedBy(approver);
        po.setApprovedAt(Instant.now());
        po = poRepository.save(po);

        notificationRepository.save(Notification.builder()
                .company(po.getCompany())
                .title("PO Approved: " + po.getPoNumber())
                .message(String.format("Purchase Order %s has been approved and is ready for goods receiving at %s.",
                        po.getPoNumber(), po.getWarehouse().getName()))
                .type("PURCHASE_ORDER")
                .referenceId(po.getId().toString())
                .build());

        auditLogRepository.save(AuditLog.builder()
                .company(po.getCompany())
                .user(approver)
                .action("PURCHASE_ORDER_APPROVE")
                .module("PURCHASE_ORDER")
                .entityId(po.getId().toString())
                .details("Approved PO " + po.getPoNumber())
                .build());

        return mapToDetailDto(po);
    }

    @Transactional
    public PurchaseOrderDto rejectPurchaseOrder(UUID id, String reason) {
        assertApproverRole();
        UUID companyId = TenantContext.getTenantId();
        PurchaseOrder po = poRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase Order not found with ID: " + id));

        if (!"PENDING_APPROVAL".equals(po.getStatus())) {
            throw new BadRequestException("Only PENDING_APPROVAL purchase orders can be rejected. Current status: " + po.getStatus());
        }

        User reviewer = getCurrentUserOrNull();
        po.setStatus("REJECTED");
        po.setRejectedBy(reviewer);
        po.setRejectedAt(Instant.now());
        po.setRejectionReason(StringUtils.hasText(reason) ? reason.trim() : "Rejected by approver");
        po = poRepository.save(po);

        auditLogRepository.save(AuditLog.builder()
                .company(po.getCompany())
                .user(reviewer)
                .action("PURCHASE_ORDER_REJECT")
                .module("PURCHASE_ORDER")
                .entityId(po.getId().toString())
                .details("Rejected PO " + po.getPoNumber() + ": " + po.getRejectionReason())
                .build());

        return mapToDetailDto(po);
    }

    @Transactional
    public PurchaseOrderDto cancelPurchaseOrder(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        PurchaseOrder po = poRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase Order not found with ID: " + id));

        if ("RECEIVED".equals(po.getStatus()) || "PARTIALLY_RECEIVED".equals(po.getStatus())) {
            throw new BadRequestException("Cannot cancel a purchase order that has already received goods");
        }
        if ("CANCELLED".equals(po.getStatus())) {
            return mapToDetailDto(po);
        }

        User user = getCurrentUserOrNull();
        po.setStatus("CANCELLED");
        po = poRepository.save(po);

        auditLogRepository.save(AuditLog.builder()
                .company(po.getCompany())
                .user(user)
                .action("PURCHASE_ORDER_CANCEL")
                .module("PURCHASE_ORDER")
                .entityId(po.getId().toString())
                .details("Cancelled PO " + po.getPoNumber())
                .build());

        return mapToDetailDto(po);
    }

    @Transactional
    public PurchaseOrderDto updateStatus(UUID id, String status, String reason) {
        if (!StringUtils.hasText(status)) {
            throw new BadRequestException("Target status is required");
        }
        String target = status.trim().toUpperCase(Locale.ROOT);
        return switch (target) {
            case "PENDING_APPROVAL" -> submitForApproval(id);
            case "APPROVED" -> approvePurchaseOrder(id);
            case "REJECTED" -> rejectPurchaseOrder(id, reason);
            case "CANCELLED" -> cancelPurchaseOrder(id);
            default -> throw new BadRequestException("Unsupported status transition to: " + target);
        };
    }

    @Transactional
    public PurchaseOrderDto receiveItems(UUID id, ReceivePoItemsRequest request) {
        UUID companyId = TenantContext.getTenantId();
        PurchaseOrder po = poRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase Order not found with ID: " + id));

        if (!"APPROVED".equals(po.getStatus()) && !"PARTIALLY_RECEIVED".equals(po.getStatus())) {
            throw new BadRequestException(
                    "Goods can only be received for APPROVED or PARTIALLY_RECEIVED purchase orders. Current status: " + po.getStatus());
        }

        Company company = po.getCompany();
        Warehouse warehouse = po.getWarehouse();
        User user = getCurrentUserOrNull();

        int totalUnitsReceivedNow = 0;

        for (ReceivePoItemsRequest.ItemReceipt receipt : request.getItems()) {
            if (receipt.getQuantityReceived() == null || receipt.getQuantityReceived() <= 0) {
                continue;
            }

            PurchaseOrderItem item = po.getItems().stream()
                    .filter(i -> i.getId().equals(receipt.getItemId()))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("Item ID not found in this PO: " + receipt.getItemId()));

            int remaining = item.getOrderedQuantity() - item.getReceivedQuantity();
            if (receipt.getQuantityReceived() > remaining) {
                throw new BadRequestException(String.format(
                        "Cannot receive %d units of %s (%s). Only %d remaining to receive.",
                        receipt.getQuantityReceived(), item.getProduct().getName(), item.getProduct().getSku(), remaining));
            }

            item.setReceivedQuantity(item.getReceivedQuantity() + receipt.getQuantityReceived());
            totalUnitsReceivedNow += receipt.getQuantityReceived();

            // Increase stock in warehouse
            Product product = item.getProduct();
            Inventory inventory = inventoryRepository
                    .findByCompanyIdAndProductIdAndWarehouseId(companyId, product.getId(), warehouse.getId())
                    .orElseGet(() -> Inventory.builder()
                            .company(company)
                            .product(product)
                            .warehouse(warehouse)
                            .quantity(0)
                            .reservedQuantity(0)
                            .build());

            int prevStock = inventory.getQuantity();
            int newStock = prevStock + receipt.getQuantityReceived();
            inventory.setQuantity(newStock);
            inventoryRepository.save(inventory);

            // Record movement ledger
            InventoryMovement movement = InventoryMovement.builder()
                    .company(company)
                    .product(product)
                    .warehouse(warehouse)
                    .movementType("PURCHASE_RECEIPT")
                    .quantity(receipt.getQuantityReceived())
                    .previousStock(prevStock)
                    .newStock(newStock)
                    .referenceId(po.getPoNumber())
                    .notes(String.format("Goods received for PO %s from %s. %s",
                            po.getPoNumber(), po.getSupplier().getName(),
                            request.getNotes() != null ? request.getNotes() : ""))
                    .performedBy(user)
                    .build();
            movementRepository.save(movement);
        }

        if (totalUnitsReceivedNow == 0) {
            throw new BadRequestException("Please specify a positive quantity (> 0) for at least one line item");
        }

        poReceiptRepository.save(PurchaseOrderReceipt.builder()
                .company(company)
                .purchaseOrder(po)
                .warehouse(warehouse)
                .receivedBy(user)
                .totalUnitsReceived(totalUnitsReceivedNow)
                .notes(request.getNotes())
                .build());

        // Determine PO status
        boolean allFullyReceived = po.getItems().stream()
                .allMatch(i -> i.getReceivedQuantity() >= i.getOrderedQuantity());
        boolean anyReceived = po.getItems().stream()
                .anyMatch(i -> i.getReceivedQuantity() > 0);

        if (allFullyReceived) {
            po.setStatus("RECEIVED");
        } else if (anyReceived) {
            po.setStatus("PARTIALLY_RECEIVED");
        }

        po = poRepository.save(po);

        notificationRepository.save(Notification.builder()
                .company(company)
                .title("Goods Received: " + po.getPoNumber())
                .message(String.format("Received %d units for %s from %s at %s.",
                        totalUnitsReceivedNow, po.getPoNumber(), po.getSupplier().getName(), warehouse.getName()))
                .type("PURCHASE_ORDER")
                .referenceId(po.getId().toString())
                .build());

        auditLogRepository.save(AuditLog.builder()
                .company(company)
                .user(user)
                .action("PURCHASE_ORDER_RECEIVE")
                .module("PURCHASE_ORDER")
                .entityId(po.getId().toString())
                .details(String.format("Received %d units for PO %s into %s (Status: %s)",
                        totalUnitsReceivedNow, po.getPoNumber(), warehouse.getName(), po.getStatus()))
                .build());

        return mapToDetailDto(po);
    }

    private void assertApproverRole() {
        String role = TenantContext.getUserRole();
        if (role == null || !APPROVER_ROLES.contains(role)) {
            throw new AccessDeniedException("Only ADMIN can approve or reject purchase orders");
        }
    }

    private User getCurrentUserOrNull() {
        if (TenantContext.getUserId() != null) {
            return userRepository.findById(TenantContext.getUserId()).orElse(null);
        }
        return null;
    }

    private PurchaseOrderDto mapToSummaryDto(PurchaseOrder po) {
        return PurchaseOrderDto.builder()
                .id(po.getId())
                .poNumber(po.getPoNumber())
                .status(po.getStatus())
                .supplierId(po.getSupplier() != null ? po.getSupplier().getId() : null)
                .supplierName(po.getSupplier() != null ? po.getSupplier().getName() : null)
                .supplierContactPerson(po.getSupplier() != null ? po.getSupplier().getContactPerson() : null)
                .supplierEmail(po.getSupplier() != null ? po.getSupplier().getEmail() : null)
                .supplierPhone(po.getSupplier() != null ? po.getSupplier().getPhone() : null)
                .supplierPaymentTerms(po.getSupplier() != null ? po.getSupplier().getPaymentTerms() : null)
                .warehouseId(po.getWarehouse() != null ? po.getWarehouse().getId() : null)
                .warehouseName(po.getWarehouse() != null ? po.getWarehouse().getName() : null)
                .warehouseCode(po.getWarehouse() != null ? po.getWarehouse().getCode() : null)
                .subtotal(po.getSubtotal())
                .taxAmount(po.getTaxAmount())
                .additionalCharges(po.getAdditionalCharges())
                .totalAmount(po.getTotalAmount())
                .orderDate(po.getOrderDate())
                .expectedDelivery(po.getExpectedDelivery())
                .paymentTerms(po.getPaymentTerms())
                .notes(po.getNotes())
                .createdById(po.getCreatedBy() != null ? po.getCreatedBy().getId() : null)
                .createdByName(po.getCreatedBy() != null ? po.getCreatedBy().getFullName() : null)
                .submittedByName(po.getSubmittedBy() != null ? po.getSubmittedBy().getFullName() : null)
                .submittedAt(po.getSubmittedAt())
                .approvedByName(po.getApprovedBy() != null ? po.getApprovedBy().getFullName() : null)
                .approvedAt(po.getApprovedAt())
                .rejectedByName(po.getRejectedBy() != null ? po.getRejectedBy().getFullName() : null)
                .rejectedAt(po.getRejectedAt())
                .rejectionReason(po.getRejectionReason())
                .createdAt(po.getCreatedAt())
                .updatedAt(po.getUpdatedAt())
                .build();
    }

    private PurchaseOrderDto mapToDetailDto(PurchaseOrder po) {
        PurchaseOrderDto dto = mapToSummaryDto(po);
        if (po.getItems() != null) {
            dto.setItems(po.getItems().stream()
                    .map(i -> PurchaseOrderItemDto.builder()
                            .id(i.getId())
                            .productId(i.getProduct().getId())
                            .productName(i.getProduct().getName())
                            .productSku(i.getProduct().getSku())
                            .orderedQuantity(i.getOrderedQuantity())
                            .receivedQuantity(i.getReceivedQuantity())
                            .unitCost(i.getUnitCost())
                            .taxPercent(i.getTaxPercent())
                            .taxAmount(i.getTaxAmount())
                            .subtotal(i.getSubtotal())
                            .totalCost(i.getTotalCost())
                            .build())
                    .collect(Collectors.toList()));
        }
        return dto;
    }
}
