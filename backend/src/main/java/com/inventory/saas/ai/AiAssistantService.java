package com.inventory.saas.ai;

import com.inventory.saas.common.TenantContext;
import com.inventory.saas.inventory.Inventory;
import com.inventory.saas.inventory.InventoryRepository;
import com.inventory.saas.order.Order;
import com.inventory.saas.order.OrderRepository;
import com.inventory.saas.product.Product;
import com.inventory.saas.product.ProductRepository;
import com.inventory.saas.warehouse.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiAssistantService {

    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;
    private final WarehouseRepository warehouseRepository;

    @Transactional(readOnly = true)
    public AiQueryResponse queryAssistant(String rawPrompt) {
        UUID companyId = TenantContext.getTenantId();
        String prompt = rawPrompt != null ? rawPrompt.toLowerCase(Locale.ROOT) : "";

        List<Product> products = productRepository.findByCompanyId(companyId);
        List<Inventory> lowStock = inventoryRepository.findLowStockInventories(companyId);
        BigDecimal totalRev = orderRepository.getTotalRevenueByCompanyId(companyId);
        long pendingOrders = orderRepository.countPendingOrders(companyId);
        long totalWarehouses = warehouseRepository.countByCompanyId(companyId);

        List<AiQueryResponse.ReorderRecommendation> recommendations = new ArrayList<>();
        for (Inventory inv : lowStock) {
            Product p = inv.getProduct();
            int current = inv.getQuantity();
            int min = p.getMinStockLevel();
            int suggested = Math.max(min * 2 - current, 20);

            recommendations.add(AiQueryResponse.ReorderRecommendation.builder()
                    .productSku(p.getSku())
                    .productName(p.getName())
                    .currentStock(current)
                    .minStockLevel(min)
                    .suggestedReorderQuantity(suggested)
                    .supplierName(p.getSupplier() != null ? p.getSupplier().getName() : "Primary Vendor")
                    .build());
        }

        StringBuilder answer = new StringBuilder();
        List<String> suggestions = new ArrayList<>();

        if (prompt.contains("reorder") || prompt.contains("restock") || prompt.contains("low stock") || prompt.contains("critical")) {
            if (lowStock.isEmpty()) {
                answer.append("All products currently meet or exceed their minimum buffer stock levels. No critical replenishment is needed right now.");
            } else {
                answer.append(String.format("Found %d inventory items operating at or below safe buffer levels. Immediate purchase orders are recommended:\n\n", recommendations.size()));
                for (AiQueryResponse.ReorderRecommendation r : recommendations) {
                    answer.append(String.format("• **%s** (%s): %d units remaining (Min: %d). Suggested PO: **%d units** via %s.\n",
                            r.getProductName(), r.getProductSku(), r.getCurrentStock(), r.getMinStockLevel(), r.getSuggestedReorderQuantity(), r.getSupplierName()));
                }
            }
            suggestions.add("Draft Purchase Orders for low-stock SKUs");
            suggestions.add("Check supplier lead times");
            suggestions.add("View stock movements across warehouses");

        } else if (prompt.contains("revenue") || prompt.contains("sales") || prompt.contains("order")) {
            answer.append(String.format("Your organization has generated **₹%s (INR)** in total recognized sales. There are currently **%d pending orders** awaiting fulfillment across your %d active warehouses.",
                    totalRev != null ? totalRev.toPlainString() : "0.00", pendingOrders, totalWarehouses));
            suggestions.add("Which orders are awaiting shipment?");
            suggestions.add("Export orders report to CSV");
            suggestions.add("Which products have highest margin?");

        } else if (prompt.contains("warehouse") || prompt.contains("capacity") || prompt.contains("transfer")) {
            answer.append(String.format("You are operating across %d fulfillment centers. Stock can be dynamically balanced via the Inter-Warehouse Stock Transfer tool under the Inventory tab.", totalWarehouses));
            suggestions.add("Show low-stock items by warehouse");
            suggestions.add("Initiate stock transfer");
            suggestions.add("View warehouse utilization");

        } else {
            answer.append(String.format("Your catalog contains **%d active products** across %d warehouses. Currently, %d items are flagged with low-stock warnings, and %d orders are in pending status.\n\nHow can I help optimize your supply chain today?",
                    products.size(), totalWarehouses, lowStock.size(), pendingOrders));
            suggestions.add("Which items need urgent restocking?");
            suggestions.add("Summarize today's fulfillment health");
            suggestions.add("What are our top revenue generators?");
        }

        return AiQueryResponse.builder()
                .answer(answer.toString())
                .recommendations(recommendations)
                .suggestions(suggestions)
                .build();
    }
}

