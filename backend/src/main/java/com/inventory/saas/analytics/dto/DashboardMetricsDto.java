package com.inventory.saas.analytics.dto;

import com.inventory.saas.inventory.dto.InventoryMovementDto;
import com.inventory.saas.order.dto.OrderDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardMetricsDto {
    private BigDecimal totalRevenue;
    private long totalOrders;
    private long pendingOrders;
    private long lowStockCount;
    private long totalProducts;
    private long totalStockUnits;
    private long totalWarehouses;
    private long totalSuppliers;
    private long totalCustomers;

    private List<SalesTrendPoint> salesTrends;
    private List<CategoryBreakdownPoint> categoryBreakdown;
    private List<TopSellingProductPoint> topProducts;
    private List<OrderDto> recentOrders;
    private List<InventoryMovementDto> recentMovements;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SalesTrendPoint {
        private String date;
        private BigDecimal sales;
        private int orders;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryBreakdownPoint {
        private String category;
        private long count;
        private long stockUnits;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopSellingProductPoint {
        private String name;
        private String sku;
        private int unitsSold;
        private BigDecimal revenue;
    }
}

