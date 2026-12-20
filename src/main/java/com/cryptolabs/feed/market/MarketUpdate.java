package com.cryptolabs.feed.market;

import java.time.Instant;
import java.util.List;

/** Snapshot broadcast to every connected UI on each refresh cycle. */
public record MarketUpdate(
        List<Ticker> tickers,
        FeedStatus status,
        String statusDetail,
        Instant lastTickAt,
        String provider) {
}
