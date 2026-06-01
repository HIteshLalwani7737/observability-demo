# Microservices Observability Demo

A complete **distributed tracing + metrics monitoring** implementation using **OpenTelemetry**, **Prometheus**, and **Grafana** across 3 interconnected Spring Boot microservices.

---

## Services Overview

```
                        Client
                          │
                          ▼
                    ┌─────────────┐
                    │ api-gateway  │  :8080
                    │  (Port 8080) │
                    └──────┬───┬──┘
                           │   │
              ┌────────────┘   └────────────┐
              ▼                              ▼
    ┌──────────────────┐         ┌────────────────────┐
    │  order-service    │         │  inventory-service  │
    │   (Port 8081)    │────────►│    (Port 8082)      │
    └──────────────────┘         └────────────────────┘

All services export metrics to:
  ├── Prometheus    :9090   (metrics scraping)
  ├── Grafana       :3000   (dashboards)
  └── Jaeger        :16686  (distributed traces)
```

---

## What's Implemented

### ✅ OpenTelemetry Distributed Tracing
- **Automatic trace propagation** via `micrometer-tracing-bridge-otel`
- Every request gets a `traceId` that flows through all 3 services via HTTP headers
- Spans exported to **Jaeger** via OTLP protocol
- Log lines automatically include `[traceId, spanId]` — correlate logs across services

**Sample log output:**
```
INFO [api-gateway,4bf92f3577b34da6a3ce929d0e0e4736,00f067aa0ba902b7] Gateway routing order request
INFO [order-service,4bf92f3577b34da6a3ce929d0e0e4736,00f067aa0ba902b8] Processing order for customer: CUST-001  
INFO [inventory-service,4bf92f3577b34da6a3ce929d0e0e4736,00f067aa0ba902b9] Reserved 2 units of PROD-001
```
*Same `traceId` across all 3 services ↑*

### ✅ Prometheus Metrics

| Metric | Service | Description |
|--------|---------|-------------|
| `api_gateway_requests_total` | api-gateway | Total requests received |
| `api_gateway_requests_failed_total` | api-gateway | Failed requests |
| `api_gateway_request_duration_seconds` | api-gateway | P50/P95/P99 latency |
| `orders_created_total` | order-service | Orders successfully created |
| `order_processing_duration_seconds` | order-service | Order processing time |
| `inventory_reservations_total` | inventory-service | Stock reservations |
| `inventory_available_quantity` | inventory-service | Live stock level gauge |
| `inventory_low_stock_alerts_total` | inventory-service | Low stock alerts |

All Spring Boot actuator metrics also exported (JVM heap, GC, HTTP server metrics).

### ✅ Grafana Dashboards
- Import the provided `grafana-dashboard.json` for pre-built panels
- Panels: Request rate, Error rate, P95 latency, Order throughput, Inventory levels

---

## Technology Stack

| Component | Technology |
|-----------|-----------|
| Framework | Spring Boot 3.2 |
| Tracing | Micrometer Tracing + OpenTelemetry |
| Metrics | Micrometer + Prometheus |
| Trace Backend | Jaeger (all-in-one) |
| Metrics Backend | Prometheus + Grafana |
| Inter-service | Spring WebFlux WebClient |
| Build | Maven, Java 17 |

---

## Running with Docker Compose

```bash
# Start all infrastructure + microservices
docker-compose up -d

# Verify all services are up
curl http://localhost:8080/api/v1/gateway/health
curl http://localhost:8081/api/v1/orders/health
curl http://localhost:8082/api/v1/inventory/health
```

**Access UIs:**
- Jaeger UI: http://localhost:16686
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (admin/admin)

---

## Running Locally (Without Docker)

### Prerequisites
- Java 17+
- (Optional) Jaeger for traces: `docker run -p 16686:16686 -p 4318:4318 jaegertracing/all-in-one`

### Start services in order
```bash
# Terminal 1
cd inventory-service && mvn spring-boot:run

# Terminal 2
cd order-service && mvn spring-boot:run

# Terminal 3
cd api-gateway && mvn spring-boot:run
```

---

## API Reference

### Create an Order (full distributed flow)
```bash
curl -X POST http://localhost:8080/api/v1/gateway/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "productId": "PROD-001",
    "quantity": 2
  }'
```

This triggers a **distributed trace** spanning all 3 services:
1. api-gateway receives request
2. api-gateway calls order-service (traceId propagated)
3. order-service calls inventory-service (same traceId)
4. inventory-service reserves stock

View the full trace in Jaeger at http://localhost:16686

### Check Prometheus Metrics
```bash
curl http://localhost:8080/actuator/prometheus | grep api_gateway
curl http://localhost:8081/actuator/prometheus | grep orders_created
curl http://localhost:8082/actuator/prometheus | grep inventory
```

---

## Key Configuration

```yaml
# Shared across all services
management:
  tracing:
    sampling:
      probability: 1.0    # 100% sampling (reduce to 0.1 in production)
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: ${spring.application.name}  # Tags every metric with service name

logging:
  pattern:
    level: "%5p [${spring.application.name:},%X{traceId:-},%X{spanId:-}]"
    # Output: INFO [order-service,traceId,spanId]
```

---

## Prometheus Queries (PromQL Examples)

```promql
# Request rate per service (last 5 min)
rate(api_gateway_requests_total[5m])

# Error rate
rate(api_gateway_requests_failed_total[5m]) / rate(api_gateway_requests_total[5m])

# P95 latency
histogram_quantile(0.95, rate(api_gateway_request_duration_seconds_bucket[5m]))

# Orders per minute
rate(orders_created_total[1m]) * 60

# Available inventory (live gauge)
inventory_available_quantity
```

---

## Interview Talking Points

1. **Why OpenTelemetry over Spring Sleuth?** Spring Cloud Sleuth is deprecated in Spring Boot 3+. OTel is the vendor-neutral standard supported by Jaeger, Zipkin, Datadog, New Relic — one instrumentation, multiple backends.

2. **Trace propagation mechanism:** W3C TraceContext standard — `traceparent` header carries `traceId:spanId:flags`. WebClient auto-injects this header into downstream calls.

3. **Sampling strategy:** 100% in dev to see all traces. In production, use probabilistic (0.1 = 10%) or tail-based sampling (only record slow/error traces).

4. **Custom metrics vs Spring auto-metrics:** Spring Boot auto-exports 100+ JVM/HTTP metrics. Custom counters/timers/gauges add business-level signals (order rate, inventory level) that infra metrics can't provide.

5. **Prometheus pull vs push:** Prometheus scrapes (pulls) metrics every 15 seconds from `/actuator/prometheus`. This is simpler than push-based systems — services don't need to know the monitoring address.
