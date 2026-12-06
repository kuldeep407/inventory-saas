package com.inventory.saas.order;

import com.inventory.saas.audit.AuditLog;
import com.inventory.saas.audit.AuditLogRepository;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.customer.Customer;
import com.inventory.saas.customer.CustomerRepository;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.InsufficientStockException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.inventory.Inventory;
import com.inventory.saas.inventory.InventoryMovement;
import com.inventory.saas.inventory.InventoryMovementRepository;
import com.inventory.saas.inventory.InventoryRepository;
import com.inventory.saas.notification.Notification;
import com.inventory.saas.notification.NotificationRepository;
import com.inventory.saas.order.dto.*;
import com.inventory.saas.product.Product;
import com.inventory.saas.product.ProductRepository;
import com.inventory.saas.user.User;
import com.inventory.saas.user.UserRepository;
import com.inventory.saas.warehouse.Warehouse;
import com.inventory.saas.warehouse.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public PageResponse<OrderDto> getOrders(
            String query, String status, String paymentStatus, Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<Order> page = orderRepository.searchOrders(companyId, query, status, paymentStatus, pageable);
        List<OrderDto> dtos = page.getContent().stream()
                .map(this::mapToSummaryDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + id));
        return mapToDetailDto(order);
    }

    @Transactional
    public OrderDto createOrder(CreateOrderRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Customer customer = null;
        if (request.getCustomerId() != null) {
            customer = customerRepository.findByCompanyIdAndId(companyId, request.getCustomerId())
                    .orElseThrow(() -> new BadRequestException("Customer not found"));
        }

        Warehouse warehouse = warehouseRepository.findByCompanyIdAndId(companyId, request.getWarehouseId())
                .orElseThrow(() -> new BadRequestException("Warehouse not found"));

        User user = null;
        if (TenantContext.getUserId() != null) {
            user = userRepository.findById(TenantContext.getUserId()).orElse(null);
        }

        String orderNumber = "ORD-" + Year.now().getValue() + "-" + (1000 + (int)(Math.random() * 9000));

        Order order = Order.builder()
                .company(company)
                .orderNumber(orderNumber)
                .customer(customer)
                .warehouse(warehouse)
                .status("PENDING")
                .paymentStatus("UNPAID")
                .amountPaid(BigDecimal.ZERO)
                .shippingAddress(request.getShippingAddress() != null ? request.getShippingAddress() : (customer != null ? customer.getAddress() : null))
                .notes(request.getNotes())
                .createdBy(user)
                .discountAmount(request.getDiscountAmount() != null ? request.getDiscountAmount() : BigDecimal.ZERO)
                .build();

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findWithDetailsById(companyId, itemReq.getProductId())
                    .orElseThrow(() -> new BadRequestException("Product not found: " + itemReq.getProductId()));

            BigDecimal price = itemReq.getUnitPrice() != null ? itemReq.getUnitPrice() : product.getSellingPrice();
            BigDecimal taxPct = itemReq.getTaxPercent() != null
                    ? itemReq.getTaxPercent()
                    : (product.getTaxPercent() != null ? product.getTaxPercent() : BigDecimal.ZERO);
            BigDecimal itemSubtotal = price.multiply(BigDecimal.valueOf(itemReq.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal itemTax = itemSubtotal.multiply(taxPct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            subtotal = subtotal.add(itemSubtotal);
            totalTax = totalTax.add(itemTax);

            OrderItem item = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(price)
                    .taxPercent(taxPct)
                    .subtotal(itemSubtotal)
                    .build();
            order.addItem(item);
        }

        order.setSubtotal(subtotal);
        order.setTaxAmount(totalTax);
        BigDecimal discount = order.getDiscountAmount();
        BigDecimal total = subtotal.add(totalTax).subtract(discount);
        order.setTotalAmount(total.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : total);

        order = orderRepository.save(order);

        // Notification
        Notification notification = Notification.builder()
                .company(company)
                .title("New Order Created: " + order.getOrderNumber())
                .message(String.format("Order %s was created for %s with total %s %s.",
                        order.getOrderNumber(),
                        customer != null ? customer.getName() : "Guest",
                        company.getCurrency(),
                        order.getTotalAmount()))
                .type("ORDER_CREATED")
                .referenceId(order.getId().toString())
                .build();
        notificationRepository.save(notification);

        // Audit Log
        AuditLog audit = AuditLog.builder()
                .company(company)
                .user(user)
                .action("ORDER_CREATE")
                .module("ORDER")
                .entityId(order.getId().toString())
                .details("Created order " + order.getOrderNumber())
                .build();
        auditLogRepository.save(audit);

        return mapToDetailDto(order);
    }

    @Transactional
    public OrderDto updateOrderStatus(UUID id, UpdateOrderStatusRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Order order = orderRepository.findWithItemsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with ID: " + id));

        String oldStatus = order.getStatus();
        String newStatus = request.getStatus().toUpperCase();

        if (request.getPaymentStatus() != null
                && !request.getPaymentStatus().equalsIgnoreCase(order.getPaymentStatus())) {
            throw new BadRequestException(
                    "Direct payment status overrides are disabled. Use Razorpay Payment Links or an audited Payment Adjustment.");
        }
        if (request.getNotes() != null) {
            order.setNotes(request.getNotes());
        }

        if (!oldStatus.equalsIgnoreCase(newStatus)) {
            handleStatusTransition(order, oldStatus, newStatus);
            order.setStatus(newStatus);
        }

        order = orderRepository.save(order);
        return mapToDetailDto(order);
    }

    private void handleStatusTransition(Order order, String oldStatus, String newStatus) {
        UUID companyId = order.getCompany().getId();
        Warehouse warehouse = order.getWarehouse();
        User user = null;
        if (TenantContext.getUserId() != null) {
            user = userRepository.findById(TenantContext.getUserId()).orElse(null);
        }

        // 1. Moving into CONFIRMED or PROCESSING from PENDING/DRAFT: Reserve stock
        if (("PENDING".equals(oldStatus) || "DRAFT".equals(oldStatus)) &&
                ("CONFIRMED".equals(newStatus) || "PROCESSING".equals(newStatus))) {
            for (OrderItem item : order.getItems()) {
                Inventory inventory = inventoryRepository
                        .findByCompanyIdAndProductIdAndWarehouseId(companyId, item.getProduct().getId(), warehouse.getId())
                        .orElseThrow(() -> new InsufficientStockException(
                                "No stock record for " + item.getProduct().getName() + " in warehouse " + warehouse.getName()));

                if (inventory.getAvailableQuantity() < item.getQuantity()) {
                    throw new InsufficientStockException(String.format(
                            "Cannot confirm order. Insufficient stock for %s (%s). Available: %d, Required: %d",
                            item.getProduct().getName(), item.getProduct().getSku(),
                            inventory.getAvailableQuantity(), item.getQuantity()));
                }

                inventory.setReservedQuantity(inventory.getReservedQuantity() + item.getQuantity());
                inventoryRepository.save(inventory);
            }
        }

        // 2. Moving to SHIPPED: Fulfill stock (decrement inventory quantity & reserved)
        if ("SHIPPED".equals(newStatus) && !"SHIPPED".equals(oldStatus) && !"DELIVERED".equals(oldStatus)) {
            for (OrderItem item : order.getItems()) {
                Inventory inventory = inventoryRepository
                        .findByCompanyIdAndProductIdAndWarehouseId(companyId, item.getProduct().getId(), warehouse.getId())
                        .orElseThrow(() -> new InsufficientStockException(
                                "No stock found for product: " + item.getProduct().getName()));

                int prevStock = inventory.getQuantity();
                int fulfillQty = item.getQuantity();
                int newStock = Math.max(0, prevStock - fulfillQty);

                // release reserve
                int newReserved = Math.max(0, inventory.getReservedQuantity() - fulfillQty);
                inventory.setReservedQuantity(newReserved);
                inventory.setQuantity(newStock);
                inventoryRepository.save(inventory);

                InventoryMovement movement = InventoryMovement.builder()
                        .company(order.getCompany())
                        .product(item.getProduct())
                        .warehouse(warehouse)
                        .movementType("ORDER_FULFILLMENT")
                        .quantity(fulfillQty)
                        .previousStock(prevStock)
                        .newStock(newStock)
                        .referenceId(order.getOrderNumber())
                        .notes("Fulfillment of order " + order.getOrderNumber())
                        .performedBy(user)
                        .build();
                movementRepository.save(movement);
            }
        }

        // 3. Moving to CANCELLED: Release reservations if it was CONFIRMED or PROCESSING
        if ("CANCELLED".equals(newStatus) && ("CONFIRMED".equals(oldStatus) || "PROCESSING".equals(oldStatus))) {
            for (OrderItem item : order.getItems()) {
                inventoryRepository
                        .findByCompanyIdAndProductIdAndWarehouseId(companyId, item.getProduct().getId(), warehouse.getId())
                        .ifPresent(inv -> {
                            int newReserved = Math.max(0, inv.getReservedQuantity() - item.getQuantity());
                            inv.setReservedQuantity(newReserved);
                            inventoryRepository.save(inv);
                        });
            }
        }

        // Audit Log
        AuditLog audit = AuditLog.builder()
                .company(order.getCompany())
                .user(user)
                .action("ORDER_STATUS_UPDATE")
                .module("ORDER")
                .entityId(order.getId().toString())
                .details(String.format("Order %s status changed from %s to %s",
                        order.getOrderNumber(), oldStatus, newStatus))
                .build();
        auditLogRepository.save(audit);
    }

    private OrderDto mapToSummaryDto(Order order) {
        BigDecimal total = order.getTotalAmount() != null ? order.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = order.getAmountPaid() != null ? order.getAmountPaid() : BigDecimal.ZERO;
        BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);

        return OrderDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .status(order.getStatus())
                .paymentStatus(order.getPaymentStatus())
                .customerId(order.getCustomer() != null ? order.getCustomer().getId() : null)
                .customerName(order.getCustomer() != null ? order.getCustomer().getName() : "Walk-in Customer")
                .customerEmail(order.getCustomer() != null ? order.getCustomer().getEmail() : null)
                .customerPhone(order.getCustomer() != null ? order.getCustomer().getPhone() : null)
                .warehouseId(order.getWarehouse() != null ? order.getWarehouse().getId() : null)
                .warehouseName(order.getWarehouse() != null ? order.getWarehouse().getName() : null)
                .warehouseCode(order.getWarehouse() != null ? order.getWarehouse().getCode() : null)
                .subtotal(order.getSubtotal())
                .taxAmount(order.getTaxAmount())
                .discountAmount(order.getDiscountAmount())
                .totalAmount(total)
                .amountPaid(paid)
                .remainingAmount(remaining)
                .lastPaymentAt(order.getLastPaymentAt())
                .shippingAddress(order.getShippingAddress())
                .notes(order.getNotes())
                .createdById(order.getCreatedBy() != null ? order.getCreatedBy().getId() : null)
                .createdByName(order.getCreatedBy() != null ? order.getCreatedBy().getFullName() : null)
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private OrderDto mapToDetailDto(Order order) {
        OrderDto dto = mapToSummaryDto(order);
        if (order.getItems() != null) {
            dto.setItems(order.getItems().stream()
                    .map(i -> OrderItemDto.builder()
                            .id(i.getId())
                            .productId(i.getProduct().getId())
                            .productName(i.getProduct().getName())
                            .productSku(i.getProduct().getSku())
                            .quantity(i.getQuantity())
                            .unitPrice(i.getUnitPrice())
                            .taxPercent(i.getTaxPercent())
                            .subtotal(i.getSubtotal())
                            .build())
                    .collect(Collectors.toList()));
        }
        return dto;
    }
}

