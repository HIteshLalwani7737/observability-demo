package com.hitesh.obs.controller;
import com.hitesh.obs.model.Order;
import com.hitesh.obs.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;
    @PostMapping
    public Mono<Order> createOrder(@RequestBody Map<String, Object> request) {
        return orderService.createOrder(request);
    }
    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrder(@PathVariable String orderId) {
        return orderService.getOrder(orderId).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }
    @GetMapping
    public List<Order> getAllOrders() { return orderService.getAllOrders(); }
    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("status","UP","service","order-service"); }
}
