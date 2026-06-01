package com.hitesh.obs.service;

import com.hitesh.obs.model.Order;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class OrderService {
    private final Counter ordersCreatedCounter;
    private final Timer orderProcessingTimer;
    private final WebClient.Builder webClientBuilder;
    private final Map<String, Order> orderStore = new HashMap<>();

    @Value("${services.inventory-service.url:http://localhost:8082}")
    private String inventoryServiceUrl;

    public OrderService(MeterRegistry registry, WebClient.Builder webClientBuilder) {
        this.webClientBuilder = webClientBuilder;
        this.ordersCreatedCounter = Counter.builder("orders_created_total")
            .description("Total orders created").tag("service","order-service").register(registry);
        this.orderProcessingTimer = Timer.builder("order_processing_duration_seconds")
            .description("Time to process an order").tag("service","order-service").register(registry);
    }

    /**
     * Creates an order and calls inventory-service to reserve stock.
     * Trace context is automatically propagated via WebClient instrumentation.
     */
    public Mono<Order> createOrder(Map<String, Object> request) {
        return orderProcessingTimer.record(() -> {
            log.info("Processing order for customer: {}", request.get("customerId"));
            String productId = (String) request.getOrDefault("productId", "PROD-001");
            int qty = (int) request.getOrDefault("quantity", 1);

            // Call inventory service to check & reserve stock
            return webClientBuilder.build()
                .post().uri(inventoryServiceUrl + "/api/v1/inventory/reserve")
                .bodyValue(Map.of("productId", productId, "quantity", qty))
                .retrieve().bodyToMono(Map.class)
                .map(invResponse -> {
                    Order order = Order.builder()
                        .orderId("ORD-" + UUID.randomUUID().toString().substring(0,8).toUpperCase())
                        .customerId((String) request.getOrDefault("customerId","CUST-001"))
                        .productId(productId)
                        .quantity(qty)
                        .totalAmount(BigDecimal.valueOf(qty * 500.0))
                        .status("CONFIRMED")
                        .createdAt(LocalDateTime.now())
                        .build();
                    orderStore.put(order.getOrderId(), order);
                    ordersCreatedCounter.increment();
                    log.info("Order {} created successfully", order.getOrderId());
                    return order;
                })
                .onErrorResume(e -> {
                    log.error("Inventory reservation failed: {}", e.getMessage());
                    Order failed = Order.builder().orderId("ERR").status("FAILED")
                        .createdAt(LocalDateTime.now()).build();
                    return Mono.just(failed);
                });
        });
    }

    public Optional<Order> getOrder(String orderId) { return Optional.ofNullable(orderStore.get(orderId)); }
    public List<Order> getAllOrders() { return new ArrayList<>(orderStore.values()); }
}
