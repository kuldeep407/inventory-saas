package com.inventory.saas.inventory;

import com.inventory.saas.common.ApiResponse;
import com.inventory.saas.common.PageResponse;
import com.inventory.saas.inventory.dto.InventoryDto;
import com.inventory.saas.inventory.dto.InventoryMovementDto;
import com.inventory.saas.inventory.dto.StockAdjustmentRequest;
import com.inventory.saas.inventory.dto.StockTransferRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Inventory", description = "Endpoints for inventory balances, ledger movements, adjustments and transfers")
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @Operation(summary = "Get paginated inventory levels with warehouse and product filters")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<InventoryDto>>> getInventories(
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) UUID productId,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(ApiResponse.success(inventoryService.getInventories(warehouseId, productId, pageable)));
    }

    @Operation(summary = "Get warehouse inventory breakdown for a specific product")
    @GetMapping("/product/{productId}")
    public ResponseEntity<ApiResponse<List<InventoryDto>>> getInventoryByProduct(@PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.success(inventoryService.getInventoryByProduct(productId)));
    }

    @Operation(summary = "Get auditable inventory movement ledger with filters")
    @GetMapping("/movements")
    public ResponseEntity<ApiResponse<PageResponse<InventoryMovementDto>>> getMovements(
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) String type,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(ApiResponse.success(inventoryService.getMovements(productId, warehouseId, type, pageable)));
    }

    @Operation(summary = "Get products currently at or below minimum stock threshold")
    @GetMapping("/low-stock")
    public ResponseEntity<ApiResponse<List<InventoryDto>>> getLowStockInventories() {
        return ResponseEntity.ok(ApiResponse.success(inventoryService.getLowStockInventories()));
    }

    @Operation(summary = "Perform manual stock count adjustment (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/adjust")
    public ResponseEntity<ApiResponse<InventoryDto>> adjustStock(@Valid @RequestBody StockAdjustmentRequest request) {
        InventoryDto updated = inventoryService.adjustStock(request);
        return ResponseEntity.ok(ApiResponse.success("Stock adjusted successfully", updated));
    }

    @Operation(summary = "Transfer stock between warehouses (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<Void>> transferStock(@Valid @RequestBody StockTransferRequest request) {
        inventoryService.transferStock(request);
        return ResponseEntity.ok(ApiResponse.success("Stock transferred successfully", null));
    }
}

