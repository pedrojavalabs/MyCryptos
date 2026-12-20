package com.cryptolabs.feed.market;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Random-walk prices for offline development, demos and load tests. Not market data. */
public class SimulatedMarketFeed implements MarketFeed {

    /** Rough starting levels so the demo looks plausible; they are not real quotes. */
    private static final Map<String, Double> SEEDS = Map.ofEntries(
            Map.entry("BTCUSDT", 95_000.0), Map.entry("ETHUSDT", 3_400.0),
            Map.entry("SOLUSDT", 180.0), Map.entry("BNBUSDT", 650.0),
            Map.entry("XRPUSDT", 2.2), Map.entry("ADAUSDT", 0.85),
            Map.entry("DOGEUSDT", 0.30), Map.entry("AVAXUSDT", 35.0),
            Map.entry("DOTUSDT", 6.5), Map.entry("LINKUSDT", 20.0),
            Map.entry("LTCUSDT", 100.0), Map.entry("TRXUSDT", 0.25),
            Map.entry("PEPEUSDT", 0.000018));

    private static final MathContext MC = new MathContext(8);

    private final List<String> symbols;
    private final Random random = new Random();
    private final Map<String, double[]> state = new HashMap<>(); // open, price, high, low, baseVol
    private ScheduledExecutorService executor;

    public SimulatedMarketFeed(List<String> symbols) {
        this.symbols = List.copyOf(symbols);
    }

    @Override
    public String name() {
        return "Simulator";
    }

    @Override
    public void start(FeedListener listener) {
        for (String s : symbols) {
            double p = SEEDS.getOrDefault(s, 1 + random.nextDouble() * 50);
            double open = p * (1 + random.nextGaussian() * 0.03);
            state.put(s, new double[] {open, p, Math.max(p, open) * 1.01, Math.min(p, open) * 0.99, 1_000_000 / p});
        }
        listener.onStatus(FeedStatus.SIMULATED, "Random-walk demo prices");
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "simulated-feed");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleAtFixedRate(() -> tick(listener), 0, 500, TimeUnit.MILLISECONDS);
    }

    private void tick(FeedListener listener) {
        Instant now = Instant.now();
        for (String s : symbols) {
            double[] st = state.get(s);
            st[1] *= 1 + random.nextGaussian() * 0.0008;
            st[2] = Math.max(st[2], st[1]);
            st[3] = Math.min(st[3], st[1]);
            st[4] += random.nextDouble() * 50_000 / st[1];
            listener.onTicker(new Ticker(s, bd(st[1]), bd(st[0]), bd(st[2]), bd(st[3]),
                    bd(st[4]), bd(st[4] * st[1]), now));
        }
    }

    private static BigDecimal bd(double v) {
        return new BigDecimal(v, MC);
    }

    @Override
    public void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
