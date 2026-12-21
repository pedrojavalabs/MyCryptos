package com.cryptolabs.feed.config;

import com.cryptolabs.feed.market.KrakenMarketFeed;
import com.cryptolabs.feed.market.MarketFeed;
import com.cryptolabs.feed.market.SimulatedMarketFeed;
import java.time.Duration;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeedConfig {

    @Bean
    public MarketFeed marketFeed(CryptoFeedProperties props) {
        return switch (props.provider().toLowerCase(Locale.ROOT)) {
            case "kraken" -> new KrakenMarketFeed(
                    props.krakenUrl(), props.symbols(), Duration.ofSeconds(props.staleAfterSeconds()));
            case "simulated" -> new SimulatedMarketFeed(props.symbols());
            default -> throw new IllegalStateException(
                    "Unknown cryptofeed.provider '" + props.provider() + "' (use kraken or simulated)");
        };
    }
}
