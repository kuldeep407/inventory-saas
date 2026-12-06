package com.inventory.saas.analytics;

import com.inventory.saas.analytics.dto.DashboardMetricsDto;
import com.inventory.saas.category.Category;
import com.inventory.saas.category.CategoryRepository;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.customer.CustomerRepository;
import com.inventory.saas.inventory.Inventory;
import com.inventory.saas.inventory.InventoryMovement;
import com.inventory.saas.inventory.InventoryMovementRepository;
import com.inventory.saas.inventory.InventoryRepository;
import com.inventory.saas.inventory.dto.InventoryMovementDto;
import com.inventory.saas.order.Order;
import com.inventory.saas.order.OrderItem;
import com.inventory.saas.order.OrderRepository;
import com.inventory.saas.order.dto.OrderDto;
import com.inventory.saas.product.Product;
import com.inventory.saas.product.ProductRepository;
import com.inventory.saas.supplier.SupplierRepository;
import com.inventory.saas.warehouse.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import com.inventory.saas.exception.BadRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final WarehouseRepository warehouseRepository;
    private final SupplierRepository supplierRepository;
    private final CustomerRepository customerRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryMovementRepository movementRepository;

    @Transactional(readOnly = true)
    public DashboardMetricsDto getDashboardMetrics() {
        return getDashboardMetrics("6M");
    }

    @Transactional(readOnly = true)
    public DashboardMetricsDto getDashboardMetrics(String range) {
        UUID companyId = TenantContext.getTenantId();

        BigDecimal totalRevenue = orderRepository.getTotalRevenueByCompanyId(companyId);
        long totalOrders = orderRepository.countByCompanyId(companyId);
        long pendingOrders = orderRepository.countPendingOrders(companyId);
        long totalProducts = productRepository.countByCompanyId(companyId);
        long totalStockUnits = inventoryRepository.getTotalStockUnitsByCompanyId(companyId);
        long totalWarehouses = warehouseRepository.countByCompanyId(companyId);
        long totalSuppliers = supplierRepository.countByCompanyId(companyId);
        long totalCustomers = customerRepository.countByCompanyId(companyId);

        List<Inventory> lowStockList = inventoryRepository.findLowStockInventories(companyId);
        long lowStockCount = lowStockList.size();

        // Recent orders (last 5)
        List<Order> recentOrdersList = orderRepository.findRecentOrders(companyId, PageRequest.of(0, 5));
        List<OrderDto> recentOrders = recentOrdersList.stream().map(o -> OrderDto.builder()
                .id(o.getId())
                .orderNumber(o.getOrderNumber())
                .status(o.getStatus())
                .paymentStatus(o.getPaymentStatus())
                .customerName(o.getCustomer() != null ? o.getCustomer().getName() : "Guest")
                .totalAmount(o.getTotalAmount())
                .createdAt(o.getCreatedAt())
                .build()).collect(Collectors.toList());

        // Recent movements (last 5)
        List<InventoryMovement> recentMvmtList = movementRepository.findRecentMovements(companyId, PageRequest.of(0, 5));
        List<InventoryMovementDto> recentMovements = recentMvmtList.stream().map(m -> InventoryMovementDto.builder()
                .id(m.getId())
                .productName(m.getProduct().getName())
                .productSku(m.getProduct().getSku())
                .warehouseName(m.getWarehouse().getName())
                .movementType(m.getMovementType())
                .quantity(m.getQuantity())
                .newStock(m.getNewStock())
                .createdAt(m.getCreatedAt())
                .build()).collect(Collectors.toList());

        List<DashboardMetricsDto.SalesTrendPoint> salesTrends = buildSalesTrends(companyId, range);

        // Category breakdown
        List<Category> categories = categoryRepository.findByCompanyId(companyId);
        List<Product> products = productRepository.findByCompanyId(companyId);
        Map<UUID, Long> productStockMap = new HashMap<>();
        for (Product p : products) {
            Integer st = inventoryRepository.getTotalStockByProductId(companyId, p.getId());
            productStockMap.put(p.getId(), (long) (st != null ? st : 0));
        }

        List<DashboardMetricsDto.CategoryBreakdownPoint> categoryBreakdown = categories.stream().map(cat -> {
            long pCount = products.stream().filter(p -> p.getCategory() != null && p.getCategory().getId().equals(cat.getId())).count();
            long units = products.stream()
                    .filter(p -> p.getCategory() != null && p.getCategory().getId().equals(cat.getId()))
                    .mapToLong(p -> productStockMap.getOrDefault(p.getId(), 0L))
                    .sum();

            return DashboardMetricsDto.CategoryBreakdownPoint.builder()
                    .category(cat.getName())
                    .count(pCount)
                    .stockUnits(units)
                    .build();
        }).collect(Collectors.toList());

        // Top selling products (from recent 30 days of non-cancelled orders)
        List<Order> pastOrders = orderRepository.findOrdersSince(companyId, Instant.now().minus(30, ChronoUnit.DAYS));
        Map<String, int[]> productSales = new HashMap<>(); // [units, revenue]
        for (Order o : pastOrders) {
            if (o.getItems() != null) {
                for (OrderItem it : o.getItems()) {
                    String key = it.getProduct().getName() + "###" + it.getProduct().getSku();
                    int[] curr = productSales.computeIfAbsent(key, k -> new int[2]);
                    curr[0] += it.getQuantity();
                    curr[1] += it.getSubtotal().intValue();
                }
            }
        }

        List<DashboardMetricsDto.TopSellingProductPoint> topProducts = productSales.entrySet().stream()
                .map(e -> {
                    String[] parts = e.getKey().split("###");
                    return DashboardMetricsDto.TopSellingProductPoint.builder()
                            .name(parts[0])
                            .sku(parts[1])
                            .unitsSold(e.getValue()[0])
                            .revenue(BigDecimal.valueOf(e.getValue()[1]))
                            .build();
                })
                .sorted((a, b) -> Integer.compare(b.getUnitsSold(), a.getUnitsSold()))
                .limit(5)
                .collect(Collectors.toList());

        return DashboardMetricsDto.builder()
                .totalRevenue(totalRevenue != null ? totalRevenue : BigDecimal.ZERO)
                .totalOrders(totalOrders)
                .pendingOrders(pendingOrders)
                .lowStockCount(lowStockCount)
                .totalProducts(totalProducts)
                .totalStockUnits(totalStockUnits)
                .totalWarehouses(totalWarehouses)
                .totalSuppliers(totalSuppliers)
                .totalCustomers(totalCustomers)
                .salesTrends(salesTrends)
                .categoryBreakdown(categoryBreakdown)
                .topProducts(topProducts)
                .recentOrders(recentOrders)
                .recentMovements(recentMovements)
                .build();
    }

    @Transactional(readOnly = true)
    public byte[] exportInventoryCsv() {
        UUID companyId = TenantContext.getTenantId();
        List<Inventory> inventories = inventoryRepository.findAllByCompanyIdWithDetails(companyId);
        List<Product> allProducts = productRepository.findByCompanyId(companyId);

        Set<UUID> productIdsWithInventory = inventories.stream()
                .map(i -> i.getProduct().getId())
                .collect(Collectors.toSet());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            writer.println("Product Name,SKU,Barcode,Category,Warehouse,Available Stock,Reserved Stock,Currency,Unit Cost (INR),Selling Price (INR),Tax Percentage,Inventory Valuation (INR),Stock Status");

            for (Inventory inv : inventories) {
                Product p = inv.getProduct();
                int physicalQty = inv.getQuantity() != null ? inv.getQuantity() : 0;
                int reservedQty = inv.getReservedQuantity() != null ? inv.getReservedQuantity() : 0;
                int availableQty = Math.max(0, physicalQty - reservedQty);
                BigDecimal costPrice = p.getCostPrice() != null ? p.getCostPrice() : BigDecimal.ZERO;
                BigDecimal sellingPrice = p.getSellingPrice() != null ? p.getSellingPrice() : BigDecimal.ZERO;
                BigDecimal taxPercent = p.getTaxPercent() != null ? p.getTaxPercent() : BigDecimal.ZERO;
                BigDecimal valuation = costPrice.multiply(BigDecimal.valueOf(physicalQty));
                int minLevel = p.getMinStockLevel() != null ? p.getMinStockLevel() : 0;

                String stockStatus;
                if (!"ACTIVE".equalsIgnoreCase(p.getStatus())) {
                    stockStatus = p.getStatus();
                } else if (physicalQty <= 0) {
                    stockStatus = "OUT_OF_STOCK";
                } else if (physicalQty <= minLevel) {
                    stockStatus = "LOW_STOCK";
                } else {
                    stockStatus = "IN_STOCK";
                }

                writer.printf("%s,%s,%s,%s,%s,%d,%d,INR,%.2f,%.2f,%.2f,%.2f,%s%n",
                        csvEscape(p.getName()),
                        csvEscape(p.getSku()),
                        csvEscape(p.getBarcode()),
                        csvEscape(p.getCategory() != null ? p.getCategory().getName() : "Unassigned"),
                        csvEscape(inv.getWarehouse() != null ? inv.getWarehouse().getName() : "Unassigned"),
                        availableQty,
                        reservedQty,
                        costPrice,
                        sellingPrice,
                        taxPercent,
                        valuation,
                        csvEscape(stockStatus)
                );
            }

            // Include products without warehouse stock rows so empty/uninitialized SKUs still appear
            for (Product p : allProducts) {
                if (!productIdsWithInventory.contains(p.getId())) {
                    BigDecimal costPrice = p.getCostPrice() != null ? p.getCostPrice() : BigDecimal.ZERO;
                    BigDecimal sellingPrice = p.getSellingPrice() != null ? p.getSellingPrice() : BigDecimal.ZERO;
                    BigDecimal taxPercent = p.getTaxPercent() != null ? p.getTaxPercent() : BigDecimal.ZERO;
                    String stockStatus = "ACTIVE".equalsIgnoreCase(p.getStatus()) ? "OUT_OF_STOCK" : p.getStatus();

                    writer.printf("%s,%s,%s,%s,%s,%d,%d,INR,%.2f,%.2f,%.2f,%.2f,%s%n",
                            csvEscape(p.getName()),
                            csvEscape(p.getSku()),
                            csvEscape(p.getBarcode()),
                            csvEscape(p.getCategory() != null ? p.getCategory().getName() : "Unassigned"),
                            csvEscape("Unassigned"),
                            0,
                            0,
                            costPrice,
                            sellingPrice,
                            taxPercent,
                            BigDecimal.ZERO,
                            csvEscape(stockStatus)
                    );
                }
            }
            writer.flush();
        }
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] exportOrdersCsv() {
        UUID companyId = TenantContext.getTenantId();
        List<Order> orders = orderRepository.findAllByCompanyIdWithDetails(companyId);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            writer.println("Order Number,Customer,Order Date,Order Status,Payment Status,Currency,Subtotal (INR),Tax (INR),Total Amount (INR),Warehouse,Fulfillment Status,Shipping Information");
            for (Order o : orders) {
                BigDecimal subtotal = o.getSubtotal() != null ? o.getSubtotal() : BigDecimal.ZERO;
                BigDecimal tax = o.getTaxAmount() != null ? o.getTaxAmount() : BigDecimal.ZERO;
                BigDecimal total = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;

                writer.printf("%s,%s,%s,%s,%s,INR,%.2f,%.2f,%.2f,%s,%s,%s%n",
                        csvEscape(o.getOrderNumber()),
                        csvEscape(o.getCustomer() != null ? o.getCustomer().getName() : "Walk-in Customer"),
                        csvEscape(o.getCreatedAt() != null ? o.getCreatedAt().toString() : ""),
                        csvEscape(o.getStatus()),
                        csvEscape(o.getPaymentStatus()),
                        subtotal,
                        tax,
                        total,
                        csvEscape(o.getWarehouse() != null ? o.getWarehouse().getName() : "Unassigned"),
                        csvEscape(o.getStatus()),
                        csvEscape(o.getShippingAddress())
                );
            }
            writer.flush();
        }
        return out.toByteArray();
    }

    private List<DashboardMetricsDto.SalesTrendPoint> buildSalesTrends(UUID companyId, String rawRange) {
        String normalizedRange = rawRange == null || rawRange.isBlank()
                ? "6M"
                : rawRange.trim().toUpperCase(Locale.ROOT);

        ZoneId zone = ZoneId.systemDefault();
        if ("5Y".equals(normalizedRange)) {
            int currentYear = Year.now(zone).getValue();
            int startYear = currentYear - 4;
            Instant since = LocalDate.of(startYear, 1, 1).atStartOfDay(zone).toInstant();
            List<Object[]> rows = orderRepository.aggregateYearlySalesTrends(companyId, since);

            Map<Integer, DashboardMetricsDto.SalesTrendPoint> byYear = new HashMap<>();
            for (Object[] row : rows) {
                int year = ((Number) row[0]).intValue();
                BigDecimal sales = row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO;
                int orders = ((Number) row[2]).intValue();
                byYear.put(year, DashboardMetricsDto.SalesTrendPoint.builder()
                        .date(String.valueOf(year))
                        .sales(sales)
                        .orders(orders)
                        .build());
            }

            List<DashboardMetricsDto.SalesTrendPoint> points = new ArrayList<>(5);
            for (int y = startYear; y <= currentYear; y++) {
                points.add(byYear.getOrDefault(y, DashboardMetricsDto.SalesTrendPoint.builder()
                        .date(String.valueOf(y))
                        .sales(BigDecimal.ZERO)
                        .orders(0)
                        .build()));
            }
            return points;
        }

        int monthsCount;
        DateTimeFormatter labelFormatter;
        if ("1Y".equals(normalizedRange)) {
            monthsCount = 12;
            labelFormatter = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);
        } else if ("6M".equals(normalizedRange)) {
            monthsCount = 6;
            labelFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
        } else {
            throw new BadRequestException("Unsupported dashboard range '" + rawRange + "'. Allowed values: 6M, 1Y, 5Y.");
        }

        YearMonth currentMonth = YearMonth.now(zone);
        YearMonth startMonth = currentMonth.minusMonths(monthsCount - 1L);
        Instant since = startMonth.atDay(1).atStartOfDay(zone).toInstant();
        List<Object[]> rows = orderRepository.aggregateMonthlySalesTrends(companyId, since);

        Map<YearMonth, DashboardMetricsDto.SalesTrendPoint> byMonth = new HashMap<>();
        for (Object[] row : rows) {
            int year = ((Number) row[0]).intValue();
            int month = ((Number) row[1]).intValue();
            BigDecimal sales = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
            int orders = ((Number) row[3]).intValue();
            YearMonth ym = YearMonth.of(year, month);
            byMonth.put(ym, DashboardMetricsDto.SalesTrendPoint.builder()
                    .date(ym.format(labelFormatter))
                    .sales(sales)
                    .orders(orders)
                    .build());
        }

        List<DashboardMetricsDto.SalesTrendPoint> points = new ArrayList<>(monthsCount);
        for (int i = 0; i < monthsCount; i++) {
            YearMonth ym = startMonth.plusMonths(i);
            points.add(byMonth.getOrDefault(ym, DashboardMetricsDto.SalesTrendPoint.builder()
                    .date(ym.format(labelFormatter))
                    .sales(BigDecimal.ZERO)
                    .orders(0)
                    .build()));
        }
        return points;
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "\"\"";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}

