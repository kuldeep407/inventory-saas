package com.inventory.saas.purchaseorder.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrderDto {
    private UUID id;
    private String poNumber;
    private String status;

    private UUID supplierId;
    private String supplierName;
    private String supplierContactPerson;
    private String supplierEmail;
    private String supplierPhone;
    private String supplierPaymentTerms;

    private UUID warehouseId;
    private String warehouseName;
    private String warehouseCode;

    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal additionalCharges;
    private BigDecimal totalAmount;

    private Instant orderDate;
    private Instant expectedDelivery;
    private String paymentTerms;
    private String notes;

    private UUID createdById;
    private String createdByName;

    private String submittedByName;
    private Instant submittedAt;

    private String approvedByName;
    private Instant approvedAt;

    private String rejectedByName;
    private Instant rejectedAt;
    private String rejectionReason;

    private List<PurchaseOrderItemDto> items;

    private Instant createdAt;
    private Instant updatedAt;
}
