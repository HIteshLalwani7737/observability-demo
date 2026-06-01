package com.hitesh.obs.controller;
import com.hitesh.obs.model.InventoryItem;
import com.hitesh.obs.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventoryService;

    @PostMapping("/reserve")
    public ResponseEntity<Map<String, Object>> reserve(@RequestBody Map<String, Object> request) {
        String productId = (String) request.getOrDefault("productId","PROD-001");
        int qty = (int) request.getOrDefault("quantity", 1);
        return ResponseEntity.ok(inventoryService.reserveStock(productId, qty));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<InventoryItem> getInventory(@PathVariable String productId) {
        return inventoryService.getInventory(productId).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("status","UP","service","inventory-service"); }
}
