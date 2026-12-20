package com.cryptolabs.feed.market;

/** A source of ticker updates (exchange stream, simulator, ...). */
public interface MarketFeed {

    /** Human-readable provider name shown in the UI. */
    String name();

    /** Begin streaming. Implementations must not block the caller. */
    void start(FeedListener listener);

    void stop();

    interface FeedListener {
        void onTicker(Ticker ticker);

        void onStatus(FeedStatus status, String detail);
    }
}
