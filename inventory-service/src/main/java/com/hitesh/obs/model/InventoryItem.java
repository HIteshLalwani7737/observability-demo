package com.hitesh.obs.model;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class InventoryItem {
    private String productId;
    private String productName;
    private int availableQuantity;
    private int reservedQuantity;
}
