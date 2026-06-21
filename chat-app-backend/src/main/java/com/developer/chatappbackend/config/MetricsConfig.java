package com.developer.chatappbackend.config;

import com.developer.chatappbackend.presence.PresenceService;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers domain gauges so business state shows up in Prometheus/Grafana. */
@Configuration
public class MetricsConfig {

    @Bean
    public Gauge onlineUsersGauge(MeterRegistry registry, PresenceService presenceService) {
        return Gauge.builder("chat.users.online", presenceService, p -> p.onlineUserIds().size())
                .description("Number of users with at least one live WebSocket session")
                .register(registry);
    }
}
