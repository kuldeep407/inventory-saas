package com.inventory.saas.purchaseorder.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class ReceivePoItemsRequest {

    @NotEmpty(message = "Items to receive are required")
    private List<ItemReceipt> items;

    private String notes;

    @Data
    public static class ItemReceipt {
        private UUID itemId;
        private Integer quantityReceived;
    }
}

