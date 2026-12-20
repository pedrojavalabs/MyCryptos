package com.cryptolabs.feed.market;

import com.cryptolabs.feed.config.CryptoFeedProperties;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Single shared hub between the market feed and all browser sessions.
 *
 * <p>The feed may emit many ticks per second; this service keeps only the latest tick per
 * pair and broadcasts one snapshot per refresh interval, so UI traffic stays constant
 * regardless of market activity or number of viewers.
 */
@Service
public class TickerService implements MarketFeed.FeedListener {

    private static final Logger log = LoggerFactory.getLogger(TickerService.class);

    private final MarketFeed feed;
    private final CryptoFeedProperties props;
    private final Map<String, Ticker> latest = new ConcurrentHashMap<>();
    private final Map<String, PriceHistory> history = new ConcurrentHashMap<>();
    private final List<Consumer<MarketUpdate>> listeners = new CopyOnWriteArrayList<>();

    private volatile FeedStatus status = FeedStatus.CONNECTING;
    private volatile String statusDetail = "";
    private volatile Instant lastTickAt;
    private volatile MarketUpdate current;

    public TickerService(MarketFeed feed, CryptoFeedProperties props) {
        this.feed = feed;
        this.props = props;
        props.symbols().forEach(s -> history.put(s, new PriceHistory(props.historySize())));
        this.current = new MarketUpdate(List.of(), status, statusDetail, null, feed.name());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        log.info("Starting {} feed for {} pairs", feed.name(), props.symbols().size());
        feed.start(this);
    }

    @PreDestroy
    public void stop() {
        feed.stop();
    }

    // ---- feed callbacks (feed threads) ----

    @Override
    public void onTicker(Ticker ticker) {
        if (history.containsKey(ticker.symbol())) {
            latest.put(ticker.symbol(), ticker);
            lastTickAt = Instant.now();
        }
    }

    @Override
    public void onStatus(FeedStatus status, String detail) {
        this.status = status;
        this.statusDetail = detail == null ? "" : detail;
    }

    // ---- broadcast ----

    @Scheduled(fixedRateString = "${cryptofeed.ui-refresh-ms:1000}")
    void flush() {
        List<Ticker> snapshot = new ArrayList<>(props.symbols().size());
        for (String symbol : props.symbols()) {
            Ticker t = latest.get(symbol);
            if (t != null) {
                history.get(symbol).add(t.price().doubleValue());
                snapshot.add(t);
            }
        }

        FeedStatus effective = status;
        Instant last = lastTickAt;
        if (effective == FeedStatus.LIVE && last != null
                && last.isBefore(Instant.now().minusSeconds(props.staleAfterSeconds()))) {
            effective = FeedStatus.STALE;
        }

        MarketUpdate update = new MarketUpdate(List.copyOf(snapshot), effective, statusDetail, last, feed.name());
        current = update;
        for (Consumer<MarketUpdate> listener : listeners) {
            try {
                listener.accept(update);
            } catch (RuntimeException e) {
                log.debug("Listener failed, removing", e);
                listeners.remove(listener);
            }
        }
    }

    /** @return a handle that unsubscribes when run */
    public Runnable subscribe(Consumer<MarketUpdate> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    public MarketUpdate currentUpdate() {
        return current;
    }

    public double[] history(String symbol) {
        PriceHistory h = history.get(symbol);
        return h == null ? new double[0] : h.toArray();
    }

    public Duration historyWindow() {
        return Duration.ofMillis(props.uiRefreshMs() * props.historySize());
    }

    public int viewerCount() {
        return listeners.size();
    }
}
