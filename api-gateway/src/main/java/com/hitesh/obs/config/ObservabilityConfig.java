package com.hitesh.obs.config;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class ObservabilityConfig {
    @Bean
    public Counter totalRequestCounter(MeterRegistry registry) {
        return Counter.builder("api_gateway_requests_total").description("Total requests").tag("service","api-gateway").register(registry);
    }
    @Bean
    public Counter failedRequestCounter(MeterRegistry registry) {
        return Counter.builder("api_gateway_requests_failed_total").description("Failed requests").tag("service","api-gateway").register(registry);
    }
    @Bean
    public Timer requestTimer(MeterRegistry registry) {
        return Timer.builder("api_gateway_request_duration_seconds").description("Request duration").tag("service","api-gateway").register(registry);
    }
    @Bean
    public WebClient.Builder webClientBuilder() { return WebClient.builder(); }
}
