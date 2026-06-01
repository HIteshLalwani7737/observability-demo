package com.hitesh.obs.service;
import com.hitesh.obs.model.InventoryItem;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class InventoryService {
    private final Map<String, InventoryItem> inventory = new ConcurrentHashMap<>();
    private final Counter reservationCounter;
    private final Counter lowStockAlertCounter;

    public InventoryService(MeterRegistry registry) {
        // Pre-populate inventory
        inventory.put("PROD-001", InventoryItem.builder().productId("PROD-001").productName("Laptop").availableQuantity(100).reservedQuantity(0).build());
        inventory.put("PROD-002", InventoryItem.builder().productId("PROD-002").productName("Phone").availableQuantity(200).reservedQuantity(0).build());

        reservationCounter = Counter.builder("inventory_reservations_total").description("Total inventory reservations").tag("service","inventory-service").register(registry);
        lowStockAlertCounter = Counter.builder("inventory_low_stock_alerts_total").description("Low stock alerts fired").tag("service","inventory-service").register(registry);

        // Gauge: expose available quantity in Prometheus
        Gauge.builder("inventory_available_quantity", inventory, inv -> inv.values().stream().mapToInt(InventoryItem::getAvailableQuantity).sum())
            .description("Total available inventory").tag("service","inventory-service").register(registry);
    }

    public Map<String, Object> reserveStock(String productId, int quantity) {
        InventoryItem item = inventory.getOrDefault(productId,
            InventoryItem.builder().productId(productId).productName("Unknown").availableQuantity(50).reservedQuantity(0).build());

        if (item.getAvailableQuantity() >= quantity) {
            item.setAvailableQuantity(item.getAvailableQuantity() - quantity);
            item.setReservedQuantity(item.getReservedQuantity() + quantity);
            inventory.put(productId, item);
            reservationCounter.increment();
            if (item.getAvailableQuantity() < 10) {
                lowStockAlertCounter.increment();
                log.warn("LOW STOCK ALERT: {} has only {} units left!", productId, item.getAvailableQuantity());
            }
            log.info("Reserved {} units of {}. Remaining: {}", quantity, productId, item.getAvailableQuantity());
            return Map.of("success", true, "productId", productId, "reserved", quantity, "remaining", item.getAvailableQuantity());
        } else {
            log.warn("Insufficient stock for {}. Requested: {}, Available: {}", productId, quantity, item.getAvailableQuantity());
            return Map.of("success", false, "productId", productId, "reason", "Insufficient stock");
        }
    }

    public Optional<InventoryItem> getInventory(String productId) {
        return Optional.ofNullable(inventory.get(productId));
    }
}
