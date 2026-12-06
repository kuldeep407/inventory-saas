package com.inventory.saas.product;

import com.inventory.saas.category.Category;
import com.inventory.saas.category.CategoryRepository;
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
import com.inventory.saas.product.dto.ProductDto;
import com.inventory.saas.product.dto.ProductRequest;
import com.inventory.saas.supplier.Supplier;
import com.inventory.saas.supplier.SupplierRepository;
import com.inventory.saas.user.User;
import com.inventory.saas.user.UserRepository;
import com.inventory.saas.warehouse.Warehouse;
import com.inventory.saas.warehouse.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final CompanyRepository companyRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final WarehouseRepository warehouseRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<ProductDto> getProducts(
            String query,
            UUID categoryId,
            UUID supplierId,
            String status,
            Pageable pageable) {

        UUID companyId = TenantContext.getTenantId();
        Page<Product> page = productRepository.searchProducts(
                companyId, query, categoryId, supplierId, status, pageable);

        List<ProductDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getAllProducts() {
        UUID companyId = TenantContext.getTenantId();
        return productRepository.findByCompanyId(companyId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Product product = productRepository.findWithDetailsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));
        return mapToDto(product);
    }

    @Transactional
    public ProductDto createProduct(ProductRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        String sku = request.getSku().trim().toUpperCase();
        if (productRepository.existsByCompanyIdAndSku(companyId, sku)) {
            throw new BadRequestException("Product with SKU '" + sku + "' already exists");
        }

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findByCompanyIdAndId(companyId, request.getCategoryId())
                    .orElseThrow(() -> new BadRequestException("Invalid category ID"));
        }

        Supplier supplier = null;
        if (request.getSupplierId() != null) {
            supplier = supplierRepository.findByCompanyIdAndId(companyId, request.getSupplierId())
                    .orElseThrow(() -> new BadRequestException("Invalid supplier ID"));
        }

        int availableStock = resolveNonNegativeStock(request.getAvailableStock(), 0);

        Product product = Product.builder()
                .company(company)
                .category(category)
                .supplier(supplier)
                .sku(sku)
                .barcode(request.getBarcode())
                .name(request.getName().trim())
                .description(request.getDescription())
                .brand(request.getBrand())
                .costPrice(request.getCostPrice() != null ? request.getCostPrice() : BigDecimal.ZERO)
                .sellingPrice(request.getSellingPrice() != null ? request.getSellingPrice() : BigDecimal.ZERO)
                .taxPercent(request.getTaxPercent() != null ? request.getTaxPercent() : BigDecimal.ZERO)
                .unit(request.getUnit() != null ? request.getUnit().toUpperCase() : "PCS")
                .availableStock(availableStock)
                .imageUrl(request.getImageUrl())
                .status(request.getStatus() != null ? request.getStatus().toUpperCase() : "ACTIVE")
                .build();

        product = productRepository.save(product);
        syncWarehouseInventoryStock(company, product, availableStock, true);

        return mapToDto(product);
    }

    @Transactional
    public ProductDto updateProduct(UUID id, ProductRequest request) {
        UUID companyId = TenantContext.getTenantId();
        Product product = productRepository.findWithDetailsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));

        String newSku = request.getSku().trim().toUpperCase();
        if (!product.getSku().equalsIgnoreCase(newSku) && productRepository.existsByCompanyIdAndSku(companyId, newSku)) {
            throw new BadRequestException("SKU already taken: " + newSku);
        }

        if (request.getCategoryId() != null) {
            Category category = categoryRepository.findByCompanyIdAndId(companyId, request.getCategoryId())
                    .orElseThrow(() -> new BadRequestException("Invalid category ID"));
            product.setCategory(category);
        } else {
            product.setCategory(null);
        }

        if (request.getSupplierId() != null) {
            Supplier supplier = supplierRepository.findByCompanyIdAndId(companyId, request.getSupplierId())
                    .orElseThrow(() -> new BadRequestException("Invalid supplier ID"));
            product.setSupplier(supplier);
        } else {
            product.setSupplier(null);
        }

        product.setSku(newSku);
        product.setBarcode(request.getBarcode());
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setBrand(request.getBrand());
        product.setCostPrice(request.getCostPrice());
        product.setSellingPrice(request.getSellingPrice());
        product.setTaxPercent(request.getTaxPercent() != null ? request.getTaxPercent() : BigDecimal.ZERO);
        product.setUnit(request.getUnit() != null ? request.getUnit().toUpperCase() : "PCS");
        product.setImageUrl(request.getImageUrl());
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus().toUpperCase());
        }

        if (request.getAvailableStock() != null) {
            int targetAvailable = resolveNonNegativeStock(request.getAvailableStock(), 0);
            product.setAvailableStock(targetAvailable);
            product = productRepository.save(product);
            syncWarehouseInventoryStock(product.getCompany(), product, targetAvailable, false);
        } else {
            product = productRepository.save(product);
        }

        return mapToDto(product);
    }

    @Transactional
    public void deleteProduct(UUID id) {
        UUID companyId = TenantContext.getTenantId();
        Product product = productRepository.findWithDetailsById(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));
        productRepository.delete(product);
    }

    public ProductDto mapToDto(Product product) {
        UUID companyId = product.getCompany().getId();
        List<Inventory> inventories = inventoryRepository.findByCompanyIdAndProductId(companyId, product.getId());

        int totalStock;
        int reservedStock;
        int availableStock;
        if (inventories.isEmpty()) {
            availableStock = product.getAvailableStock() != null ? Math.max(0, product.getAvailableStock()) : 0;
            totalStock = availableStock;
            reservedStock = 0;
        } else {
            totalStock = inventories.stream()
                    .mapToInt(i -> i.getQuantity() != null ? i.getQuantity() : 0)
                    .sum();
            reservedStock = inventories.stream()
                    .mapToInt(i -> i.getReservedQuantity() != null ? i.getReservedQuantity() : 0)
                    .sum();
            availableStock = Math.max(0, totalStock - reservedStock);
        }

        return ProductDto.builder()
                .id(product.getId())
                .sku(product.getSku())
                .barcode(product.getBarcode())
                .name(product.getName())
                .description(product.getDescription())
                .brand(product.getBrand())
                .costPrice(product.getCostPrice())
                .sellingPrice(product.getSellingPrice())
                .taxPercent(product.getTaxPercent())
                .unit(product.getUnit())
                .minStockLevel(product.getMinStockLevel() != null ? product.getMinStockLevel() : 0)
                .imageUrl(product.getImageUrl())
                .status(product.getStatus())
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .supplierId(product.getSupplier() != null ? product.getSupplier().getId() : null)
                .supplierName(product.getSupplier() != null ? product.getSupplier().getName() : null)
                .totalStock(totalStock)
                .reservedStock(reservedStock)
                .availableStock(availableStock)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }

    private void syncWarehouseInventoryStock(Company company, Product product, int targetAvailable, boolean isCreate) {
        UUID companyId = company.getId();
        List<Inventory> inventories = inventoryRepository.findByCompanyIdAndProductId(companyId, product.getId());

        if (inventories.isEmpty()) {
            if (targetAvailable <= 0) {
                return;
            }
            List<Warehouse> activeWarehouses = warehouseRepository.findByCompanyIdAndStatus(companyId, "ACTIVE");
            List<Warehouse> warehouses = !activeWarehouses.isEmpty()
                    ? activeWarehouses
                    : warehouseRepository.findByCompanyId(companyId);
            if (warehouses.isEmpty()) {
                return;
            }
            Warehouse targetWarehouse = warehouses.get(0);
            Inventory inventory = Inventory.builder()
                    .company(company)
                    .product(product)
                    .warehouse(targetWarehouse)
                    .quantity(targetAvailable)
                    .reservedQuantity(0)
                    .build();
            inventoryRepository.save(inventory);
            recordStockMovement(
                    company,
                    product,
                    targetWarehouse,
                    isCreate ? "STOCK_IN" : "ADJUSTMENT",
                    targetAvailable,
                    0,
                    targetAvailable,
                    isCreate ? "Initial available stock saved with product" : "Available stock updated from product catalog"
            );
            return;
        }

        int currentAvailable = inventories.stream()
                .mapToInt(i -> Math.max(0, (i.getQuantity() != null ? i.getQuantity() : 0)
                        - (i.getReservedQuantity() != null ? i.getReservedQuantity() : 0)))
                .sum();
        int delta = targetAvailable - currentAvailable;
        if (delta == 0) {
            return;
        }

        if (delta > 0) {
            Inventory primary = inventories.get(0);
            int prevQty = primary.getQuantity() != null ? primary.getQuantity() : 0;
            int nextQty = prevQty + delta;
            primary.setQuantity(nextQty);
            inventoryRepository.save(primary);
            recordStockMovement(
                    company,
                    product,
                    primary.getWarehouse(),
                    "ADJUSTMENT",
                    delta,
                    prevQty,
                    nextQty,
                    "Available stock increased via Product & SKU Catalog"
            );
        } else {
            int remainingReduction = -delta;
            for (Inventory inv : inventories) {
                if (remainingReduction <= 0) {
                    break;
                }
                int qty = inv.getQuantity() != null ? inv.getQuantity() : 0;
                int reserved = inv.getReservedQuantity() != null ? inv.getReservedQuantity() : 0;
                int reducible = Math.max(0, qty - reserved);
                if (reducible == 0) {
                    continue;
                }
                int step = Math.min(reducible, remainingReduction);
                int nextQty = qty - step;
                inv.setQuantity(nextQty);
                inventoryRepository.save(inv);
                recordStockMovement(
                        company,
                        product,
                        inv.getWarehouse(),
                        "ADJUSTMENT",
                        step,
                        qty,
                        nextQty,
                        "Available stock reduced via Product & SKU Catalog"
                );
                remainingReduction -= step;
            }
        }
    }

    private void recordStockMovement(
            Company company,
            Product product,
            Warehouse warehouse,
            String movementType,
            int quantity,
            int previousStock,
            int newStock,
            String notes) {
        User performer = TenantContext.getUserId() != null
                ? userRepository.findById(TenantContext.getUserId()).orElse(null)
                : null;
        movementRepository.save(InventoryMovement.builder()
                .company(company)
                .product(product)
                .warehouse(warehouse)
                .movementType(movementType)
                .quantity(quantity)
                .previousStock(previousStock)
                .newStock(newStock)
                .referenceId(product.getSku())
                .notes(notes)
                .performedBy(performer)
                .build());
    }

    private int resolveNonNegativeStock(Integer requested, int fallback) {
        int resolved = requested != null ? requested : fallback;
        if (resolved < 0) {
            throw new BadRequestException("Available stock cannot be negative");
        }
        return resolved;
    }
}
