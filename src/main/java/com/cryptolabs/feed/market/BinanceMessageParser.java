package com.cryptolabs.feed.market;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Parses Binance {@code <symbol>@miniTicker} messages, either raw or wrapped
 * in the combined-stream envelope {@code {"stream": "...", "data": {...}}}.
 */
public final class BinanceMessageParser {

    private final ObjectMapper mapper = new ObjectMapper();

    public Optional<Ticker> parse(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode data = root.has("data") ? root.get("data") : root;
            if (!"24hrMiniTicker".equals(data.path("e").asText())) {
                return Optional.empty();
            }
            return Optional.of(new Ticker(
                    data.path("s").asText(),
                    decimal(data, "c"),
                    decimal(data, "o"),
                    decimal(data, "h"),
                    decimal(data, "l"),
                    decimal(data, "v"),
                    decimal(data, "q"),
                    Instant.ofEpochMilli(data.path("E").asLong())));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        return new BigDecimal(node.path(field).asText());
    }
}
