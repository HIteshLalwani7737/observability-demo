package com.hitesh.obs.controller;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.util.Map;

/**
 * API Gateway - routes to downstream microservices.
 * Distributed trace IDs are automatically propagated via W3C TraceContext headers.
 * Prometheus metrics exported at /actuator/prometheus.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/gateway")
@RequiredArgsConstructor
public class GatewayController {
    private final Counter totalRequestCounter;
    private final Counter failedRequestCounter;
    private final Timer requestTimer;
    private final WebClient.Builder webClientBuilder;
    @Value("${services.order-service.url:http://localhost:8081}") private String orderServiceUrl;
    @Value("${services.inventory-service.url:http://localhost:8082}") private String inventoryServiceUrl;

    @PostMapping("/orders")
    public Mono<Map> createOrder(@RequestBody Map<String, Object> req) {
        totalRequestCounter.increment();
        log.info("Gateway routing order request");
        return requestTimer.record(() ->
            webClientBuilder.build().post().uri(orderServiceUrl + "/api/v1/orders")
                .bodyValue(req).retrieve().bodyToMono(Map.class)
                .doOnError(e -> { failedRequestCounter.increment(); log.error("Order svc failed: {}", e.getMessage()); })
        );
    }

    @GetMapping("/inventory/{productId}")
    public Mono<Map> getInventory(@PathVariable String productId) {
        totalRequestCounter.increment();
        return webClientBuilder.build().get().uri(inventoryServiceUrl + "/api/v1/inventory/" + productId)
            .retrieve().bodyToMono(Map.class).doOnError(e -> failedRequestCounter.increment());
    }

    @GetMapping("/health")
    public Map<String, String> health() { return Map.of("status","UP","service","api-gateway"); }
}
