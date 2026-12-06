package com.inventory.saas.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiQueryResponse {
    private String answer;
    private List<String> suggestions;
    private List<ReorderRecommendation> recommendations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReorderRecommendation {
        private String productSku;
        private String productName;
        private int currentStock;
        private int minStockLevel;
        private int suggestedReorderQuantity;
        private String supplierName;
    }
}

