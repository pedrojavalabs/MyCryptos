package com.cryptolabs.feed.market;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses Kraken WebSocket v2 {@code ticker} channel messages (both {@code snapshot} and
 * {@code update}). One message can carry several pairs.
 *
 * <p>Kraken sends the last price, the 24h change, high, low, base volume and VWAP. The open price
 * 24h ago is {@code last - change} and the quote volume is {@code volume x vwap}. Kraken names
 * pairs {@code BTC/EUR}; the app's symbols drop the slash ({@code BTCEUR}).
 */
public final class KrakenMessageParser {

    private final ObjectMapper mapper = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    public List<Ticker> parse(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            if (!"ticker".equals(root.path("channel").asText())) {
                return List.of();
            }
            List<Ticker> tickers = new ArrayList<>();
            for (JsonNode d : root.path("data")) {
                Ticker t = ticker(d);
                if (t != null) {
                    tickers.add(t);
                }
            }
            return tickers;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static Ticker ticker(JsonNode d) {
        String symbol = d.path("symbol").asText();
        BigDecimal last = decimal(d, "last");
        BigDecimal change = decimal(d, "change");
        BigDecimal high = decimal(d, "high");
        BigDecimal low = decimal(d, "low");
        BigDecimal volume = decimal(d, "volume");
        if (symbol.isEmpty() || last == null || change == null || high == null || low == null || volume == null) {
            return null;
        }
        BigDecimal vwap = decimal(d, "vwap");
        BigDecimal quoteVolume = vwap != null ? volume.multiply(vwap) : volume.multiply(last);
        return new Ticker(
                toAppSymbol(symbol),
                last,
                last.subtract(change),
                high,
                low,
                volume,
                quoteVolume,
                timestamp(d));
    }

    /** {@code BTC/EUR} becomes {@code BTCEUR}. */
    static String toAppSymbol(String krakenSymbol) {
        return krakenSymbol.replace("/", "");
    }

    /** {@code BTCEUR} becomes {@code BTC/EUR}; a symbol that already has a slash is kept. */
    static String toKrakenSymbol(String appSymbol) {
        if (appSymbol.contains("/")) {
            return appSymbol;
        }
        String quote = Ticker.quoteOf(appSymbol);
        if (quote.isEmpty()) {
            throw new IllegalArgumentException("Unknown quote currency in symbol " + appSymbol);
        }
        return appSymbol.substring(0, appSymbol.length() - quote.length()) + "/" + quote;
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        return v.isNumber() ? v.decimalValue() : new BigDecimal(v.asText());
    }

    private static Instant timestamp(JsonNode d) {
        String ts = d.path("timestamp").asText("");
        try {
            return ts.isEmpty() ? Instant.now() : Instant.parse(ts);
        } catch (Exception e) {
            return Instant.now();
        }
    }
}
