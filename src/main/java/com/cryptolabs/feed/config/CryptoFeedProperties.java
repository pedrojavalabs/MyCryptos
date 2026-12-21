package com.cryptolabs.feed.config;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "cryptofeed")
public record CryptoFeedProperties(
        @DefaultValue("kraken") String provider,
        @DefaultValue({"BTCEUR", "ETHEUR", "SOLEUR"}) List<String> symbols,
        @DefaultValue("wss://ws.kraken.com/v2") String krakenUrl,
        @DefaultValue("1000") long uiRefreshMs,
        @DefaultValue("300") int historySize,
        @DefaultValue("30") int staleAfterSeconds) {

    public CryptoFeedProperties {
        symbols = symbols.stream()
                .map(s -> s.trim().replace("/", "").toUpperCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        if (symbols.isEmpty()) {
            throw new IllegalArgumentException("cryptofeed.symbols must contain at least one pair");
        }
        if (historySize < 2) {
            throw new IllegalArgumentException("cryptofeed.history-size must be >= 2");
        }
    }
}
