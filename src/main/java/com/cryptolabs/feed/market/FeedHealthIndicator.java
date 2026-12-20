package com.cryptolabs.feed.market;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/** Exposes feed state at /actuator/health for load balancers and monitoring. */
@Component("marketFeedHealthIndicator")
public class FeedHealthIndicator implements HealthIndicator {

    private final TickerService service;

    public FeedHealthIndicator(TickerService service) {
        this.service = service;
    }

    @Override
    public Health health() {
        MarketUpdate u = service.currentUpdate();
        Health.Builder builder = switch (u.status()) {
            case LIVE, SIMULATED -> Health.up();
            case CONNECTING, RECONNECTING -> Health.unknown();
            case STALE, DISCONNECTED -> Health.down();
        };
        return builder
                .withDetail("provider", u.provider())
                .withDetail("status", u.status().name())
                .withDetail("detail", u.statusDetail())
                .withDetail("lastTickAt", String.valueOf(u.lastTickAt()))
                .withDetail("pairs", u.tickers().size())
                .withDetail("viewers", service.viewerCount())
                .build();
    }
}
