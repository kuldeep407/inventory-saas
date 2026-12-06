package com.inventory.saas.inventory;

import com.inventory.saas.audit.AuditLog;
import com.inventory.saas.audit.AuditLogRepository;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.company.Company;
import com.inventory.saas.company.CompanyRepository;
import com.inventory.saas.exception.BadRequestException;
import com.inventory.saas.exception.InsufficientStockException;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.inventory.dto.InventoryDto;
import com.inventory.saas.inventory.dto.InventoryMovementDto;
import com.inventory.saas.inventory.dto.StockAdjustmentRequest;
import com.inventory.saas.inventory.dto.StockTransferRequest;
import com.inventory.saas.notification.Notification;
import com.inventory.saas.notification.NotificationRepository;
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

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public PageResponse<InventoryDto> getInventories(UUID warehouseId, UUID productId, Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<Inventory> page = inventoryRepository.findInventories(companyId, warehouseId, productId, pageable);
        List<InventoryDto> dtos = page.getContent().stream()
                .map(this::mapToInventoryDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getInventoryByProduct(UUID productId) {
        UUID companyId = TenantContext.getTenantId();
        return inventoryRepository.findByCompanyIdAndProductId(companyId, productId).stream()
                .map(this::mapToInventoryDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryMovementDto> getMovements(
            UUID productId, UUID warehouseId, String type, Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        Page<InventoryMovement> page = movementRepository.findMovements(companyId, productId, warehouseId, type, pageable);
        List<InventoryMovementDto> dtos = page.getContent().stream()
                .map(this::mapToMovementDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getLowStockInventories() {
        UUID companyId = TenantContext.getTenantId();
        return inventoryRepository.findLowStockInventories(companyId).stream()
                .map(this::mapToInventoryDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public InventoryDto adjustStock(StockAdjustmentRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Product product = productRepository.findWithDetailsById(companyId, request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        Warehouse warehouse = warehouseRepository.findByCompanyIdAndId(companyId, request.getWarehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        User user = null;
        if (TenantContext.getUserId() != null) {
            user = userRepository.findById(TenantContext.getUserId()).orElse(null);
        }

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
        int newStock = request.getNewQuantity();
        int diff = newStock - prevStock;

        inventory.setQuantity(newStock);
        inventory = inventoryRepository.save(inventory);

        InventoryMovement movement = InventoryMovement.builder()
                .company(company)
                .product(product)
                .warehouse(warehouse)
                .movementType("ADJUSTMENT")
                .quantity(Math.abs(diff))
                .previousStock(prevStock)
                .newStock(newStock)
                .referenceId("ADJ-" + System.currentTimeMillis())
                .notes(request.getNotes() != null ? request.getNotes() : "Manual stock adjustment")
                .performedBy(user)
                .build();
        movementRepository.save(movement);

        // Low stock warning notification
        if (newStock <= product.getMinStockLevel()) {
            Notification notification = Notification.builder()
                    .company(company)
                    .title("Low Stock Alert: " + product.getName())
                    .message(String.format("Product %s (%s) has fallen to %d units in %s (threshold: %d).",
                            product.getName(), product.getSku(), newStock, warehouse.getName(), product.getMinStockLevel()))
                    .type("LOW_STOCK")
                    .referenceId(product.getId().toString())
                    .build();
            notificationRepository.save(notification);
        }

        // Audit Log
        AuditLog audit = AuditLog.builder()
                .company(company)
                .user(user)
                .action("STOCK_ADJUSTMENT")
                .module("INVENTORY")
                .entityId(product.getId().toString())
                .details(String.format("Adjusted stock of %s in %s from %d to %d",
                        product.getSku(), warehouse.getName(), prevStock, newStock))
                .build();
        auditLogRepository.save(audit);

        return mapToInventoryDto(inventory);
    }

    @Transactional
    public void transferStock(StockTransferRequest request) {
        UUID companyId = TenantContext.getTenantId();
        if (request.getFromWarehouseId().equals(request.getToWarehouseId())) {
            throw new BadRequestException("Source and destination warehouses cannot be the same");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        Product product = productRepository.findWithDetailsById(companyId, request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        Warehouse fromWarehouse = warehouseRepository.findByCompanyIdAndId(companyId, request.getFromWarehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Source warehouse not found"));

        Warehouse toWarehouse = warehouseRepository.findByCompanyIdAndId(companyId, request.getToWarehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Destination warehouse not found"));

        User user = null;
        if (TenantContext.getUserId() != null) {
            user = userRepository.findById(TenantContext.getUserId()).orElse(null);
        }

        Inventory fromInventory = inventoryRepository
                .findByCompanyIdAndProductIdAndWarehouseId(companyId, product.getId(), fromWarehouse.getId())
                .orElseThrow(() -> new InsufficientStockException("No inventory found at source warehouse"));

        if (fromInventory.getAvailableQuantity() < request.getQuantity()) {
            throw new InsufficientStockException(String.format(
                    "Insufficient available stock at %s. Requested: %d, Available: %d",
                    fromWarehouse.getName(), request.getQuantity(), fromInventory.getAvailableQuantity()));
        }

        Inventory toInventory = inventoryRepository
                .findByCompanyIdAndProductIdAndWarehouseId(companyId, product.getId(), toWarehouse.getId())
                .orElseGet(() -> Inventory.builder()
                        .company(company)
                        .product(product)
                        .warehouse(toWarehouse)
                        .quantity(0)
                        .reservedQuantity(0)
                        .build());

        String transferRef = "TRF-" + System.currentTimeMillis();

        // Deduct from source
        int fromPrev = fromInventory.getQuantity();
        int fromNew = fromPrev - request.getQuantity();
        fromInventory.setQuantity(fromNew);
        inventoryRepository.save(fromInventory);

        InventoryMovement trfOut = InventoryMovement.builder()
                .company(company)
                .product(product)
                .warehouse(fromWarehouse)
                .movementType("TRANSFER_OUT")
                .quantity(request.getQuantity())
                .previousStock(fromPrev)
                .newStock(fromNew)
                .referenceId(transferRef)
                .notes(String.format("Transferred to %s. %s", toWarehouse.getName(), request.getNotes() != null ? request.getNotes() : ""))
                .performedBy(user)
                .build();
        movementRepository.save(trfOut);

        // Add to destination
        int toPrev = toInventory.getQuantity();
        int toNew = toPrev + request.getQuantity();
        toInventory.setQuantity(toNew);
        inventoryRepository.save(toInventory);

        InventoryMovement trfIn = InventoryMovement.builder()
                .company(company)
                .product(product)
                .warehouse(toWarehouse)
                .movementType("TRANSFER_IN")
                .quantity(request.getQuantity())
                .previousStock(toPrev)
                .newStock(toNew)
                .referenceId(transferRef)
                .notes(String.format("Transferred from %s. %s", fromWarehouse.getName(), request.getNotes() != null ? request.getNotes() : ""))
                .performedBy(user)
                .build();
        movementRepository.save(trfIn);

        // Audit Log
        AuditLog audit = AuditLog.builder()
                .company(company)
                .user(user)
                .action("STOCK_TRANSFER")
                .module("INVENTORY")
                .entityId(product.getId().toString())
                .details(String.format("Transferred %d units of %s from %s to %s",
                        request.getQuantity(), product.getSku(), fromWarehouse.getName(), toWarehouse.getName()))
                .build();
        auditLogRepository.save(audit);
    }

    public InventoryDto mapToInventoryDto(Inventory inventory) {
        Product p = inventory.getProduct();
        Warehouse w = inventory.getWarehouse();
        int available = inventory.getAvailableQuantity();
        boolean lowStock = inventory.getQuantity() <= p.getMinStockLevel();

        return InventoryDto.builder()
                .id(inventory.getId())
                .productId(p.getId())
                .productName(p.getName())
                .productSku(p.getSku())
                .productBrand(p.getBrand())
                .productCategory(p.getCategory() != null ? p.getCategory().getName() : "Unassigned")
                .productSellingPrice(p.getSellingPrice())
                .minStockLevel(p.getMinStockLevel())
                .warehouseId(w.getId())
                .warehouseName(w.getName())
                .warehouseCode(w.getCode())
                .quantity(inventory.getQuantity())
                .reservedQuantity(inventory.getReservedQuantity())
                .availableQuantity(available)
                .isLowStock(lowStock)
                .updatedAt(inventory.getUpdatedAt())
                .build();
    }

    public InventoryMovementDto mapToMovementDto(InventoryMovement m) {
        return InventoryMovementDto.builder()
                .id(m.getId())
                .productId(m.getProduct().getId())
                .productName(m.getProduct().getName())
                .productSku(m.getProduct().getSku())
                .warehouseId(m.getWarehouse().getId())
                .warehouseName(m.getWarehouse().getName())
                .warehouseCode(m.getWarehouse().getCode())
                .movementType(m.getMovementType())
                .quantity(m.getQuantity())
                .previousStock(m.getPreviousStock())
                .newStock(m.getNewStock())
                .referenceId(m.getReferenceId())
                .notes(m.getNotes())
                .performedById(m.getPerformedBy() != null ? m.getPerformedBy().getId() : null)
                .performedByName(m.getPerformedBy() != null ? m.getPerformedBy().getFullName() : "System")
                .createdAt(m.getCreatedAt())
                .build();
    }
}

