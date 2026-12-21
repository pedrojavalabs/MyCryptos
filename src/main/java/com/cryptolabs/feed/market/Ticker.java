package com.cryptolabs.feed.market;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.List;

/**
 * Rolling 24h snapshot for one trading pair.
 *
 * @param price       last traded price
 * @param open        price 24h ago
 * @param baseVolume  24h volume in the base asset (e.g. BTC)
 * @param quoteVolume 24h volume in the quote asset (e.g. EUR)
 */
public record Ticker(
        String symbol,
        BigDecimal price,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal baseVolume,
        BigDecimal quoteVolume,
        Instant eventTime) {

    private static final List<String> QUOTES =
            List.of("FDUSD", "USDT", "USDC", "TUSD", "EUR", "USD", "GBP", "TRY", "BTC", "ETH", "BNB");

    public double changePercent() {
        if (open == null || open.signum() == 0) {
            return 0;
        }
        return price.subtract(open).divide(open, MathContext.DECIMAL64).doubleValue() * 100.0;
    }

    public String quote() {
        return quoteOf(symbol);
    }

    /** The quote asset of a symbol such as {@code BTCEUR}, or "" if none is recognised. */
    public static String quoteOf(String symbol) {
        for (String q : QUOTES) {
            if (symbol.endsWith(q) && symbol.length() > q.length()) {
                return q;
            }
        }
        return "";
    }

    public String base() {
        String q = quote();
        return q.isEmpty() ? symbol : symbol.substring(0, symbol.length() - q.length());
    }
}
