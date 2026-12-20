package com.cryptolabs.feed.market;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Live feed from Binance's public market-data WebSocket (no API key needed).
 *
 * <p>Subscribes to one combined stream of {@code <symbol>@miniTicker} channels. Handles
 * reconnects with exponential backoff (Binance drops every connection after 24h), and a
 * watchdog forces a reconnect if the stream goes quiet.
 */
public class BinanceMarketFeed implements MarketFeed {

    private static final Logger log = LoggerFactory.getLogger(BinanceMarketFeed.class);

    private final URI uri;
    private final Duration staleAfter;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final BinanceMessageParser parser = new BinanceMessageParser();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "binance-feed");
        t.setDaemon(true);
        return t;
    });

    /** Identifies the current connection; callbacks from older connections are ignored. */
    private final AtomicInteger generation = new AtomicInteger();
    private final AtomicInteger failedAttempts = new AtomicInteger();

    private volatile FeedListener listener;
    private volatile boolean running;
    private volatile WebSocket socket;
    private volatile long lastMessageNanos = System.nanoTime();

    public BinanceMarketFeed(String baseUrl, List<String> symbols, Duration staleAfter) {
        String streams = symbols.stream()
                .map(s -> s.toLowerCase(Locale.ROOT) + "@miniTicker")
                .collect(Collectors.joining("/"));
        this.uri = URI.create(baseUrl + "?streams=" + streams);
        this.staleAfter = staleAfter;
    }

    @Override
    public String name() {
        return "Binance";
    }

    @Override
    public void start(FeedListener listener) {
        this.listener = listener;
        this.running = true;
        scheduler.execute(this::connect);
        scheduler.scheduleAtFixedRate(this::watchdog, 10, 10, TimeUnit.SECONDS);
    }

    @Override
    public void stop() {
        running = false;
        generation.incrementAndGet();
        WebSocket ws = socket;
        socket = null;
        if (ws != null) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "shutdown");
        }
        scheduler.shutdownNow();
        if (listener != null) {
            listener.onStatus(FeedStatus.DISCONNECTED, "Stopped");
        }
    }

    private void connect() {
        if (!running) {
            return;
        }
        int gen = generation.get();
        if (failedAttempts.get() == 0) {
            listener.onStatus(FeedStatus.CONNECTING, uri.getHost());
        }
        log.info("Connecting to {}", uri.getHost());
        http.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .buildAsync(uri, new Handler(gen))
                .whenComplete((ws, ex) -> {
                    if (ex != null) {
                        handleFailure(gen, rootMessage(ex));
                    } else if (gen == generation.get()) {
                        socket = ws;
                        lastMessageNanos = System.nanoTime();
                    } else {
                        ws.abort();
                    }
                });
    }

    /** Called from any thread; only the first failure of a given connection triggers a reconnect. */
    private void handleFailure(int gen, String reason) {
        if (!running || !generation.compareAndSet(gen, gen + 1)) {
            return;
        }
        WebSocket old = socket;
        socket = null;
        if (old != null) {
            old.abort();
        }
        int attempt = failedAttempts.incrementAndGet();
        long delay = Math.min(30, 1L << Math.min(attempt, 5)); // 2, 4, 8, 16, 30, 30...
        log.warn("Binance stream lost ({}). Reconnecting in {}s", reason, delay);
        listener.onStatus(FeedStatus.RECONNECTING, "Retry in " + delay + "s — " + reason);
        scheduler.schedule(this::connect, delay, TimeUnit.SECONDS);
    }

    private void watchdog() {
        if (socket != null && System.nanoTime() - lastMessageNanos > staleAfter.toNanos()) {
            handleFailure(generation.get(), "no data for " + staleAfter.toSeconds() + "s");
        }
    }

    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getClass().getSimpleName() + (root.getMessage() != null ? ": " + root.getMessage() : "");
    }

    private final class Handler implements WebSocket.Listener {

        private final int gen;
        private final StringBuilder buffer = new StringBuilder();

        Handler(int gen) {
            this.gen = gen;
        }

        @Override
        public void onOpen(WebSocket ws) {
            if (gen == generation.get()) {
                log.info("Binance stream open");
                listener.onStatus(FeedStatus.LIVE, uri.getHost());
            }
            ws.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                if (gen == generation.get()) {
                    lastMessageNanos = System.nanoTime();
                    if (failedAttempts.getAndSet(0) > 0) {
                        listener.onStatus(FeedStatus.LIVE, uri.getHost());
                    }
                    parser.parse(message).ifPresent(listener::onTicker);
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            handleFailure(gen, "closed " + statusCode + (reason.isBlank() ? "" : " " + reason));
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            handleFailure(gen, rootMessage(error));
        }
    }
}
