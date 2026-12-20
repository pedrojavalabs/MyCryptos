package com.cryptolabs.feed.portfolio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.cryptolabs.feed.market.Ticker;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PortfolioValuationTest {

    private static Ticker ticker(String symbol, String price, String open) {
        return new Ticker(symbol, new BigDecimal(price), new BigDecimal(open), null, null, null, null, Instant.now());
    }

    @Test
    void valuesHoldingsAtLivePrices() {
        List<Holding> holdings = List.of(
                new Holding(1L, "BTC", new BigDecimal("0.5")),
                new Holding(1L, "ETH", new BigDecimal("2")));
        Map<String, Ticker> tickers = Map.of(
                "BTCUSDT", ticker("BTCUSDT", "100000", "80000"),  // +25%
                "ETHUSDT", ticker("ETHUSDT", "4000", "5000"));    // -20%

        PortfolioValuation v = PortfolioValuation.of(holdings, tickers);

        // 0.5*100000 + 2*4000 = 58000; a day ago 0.5*80000 + 2*5000 = 50000
        assertThat(v.total()).isEqualByComparingTo("58000");
        assertThat(v.change24h()).isEqualByComparingTo("8000");
        assertThat(v.change24hPercent()).isCloseTo(16.0, within(1e-9));
        assertThat(v.unpriced()).isZero();

        assertThat(v.rows()).extracting(PortfolioValuation.Row::asset).containsExactly("BTC", "ETH"); // by value
        assertThat(v.rows().get(0).value()).isEqualByComparingTo("50000");
        assertThat(v.rows().get(0).allocation()).isCloseTo(50000.0 / 58000 * 100, within(1e-9));
        assertThat(v.rows().get(1).changePercent()).isCloseTo(-20.0, within(1e-9));
    }

    @Test
    void holdingWithoutPriceIsListedLastAndExcludedFromTotal() {
        List<Holding> holdings = List.of(
                new Holding(1L, "AAA", new BigDecimal("10")),
                new Holding(1L, "SOL", new BigDecimal("3")));
        Map<String, Ticker> tickers = Map.of("SOLUSDT", ticker("SOLUSDT", "200", "200"));

        PortfolioValuation v = PortfolioValuation.of(holdings, tickers);

        assertThat(v.total()).isEqualByComparingTo("600");
        assertThat(v.unpriced()).isEqualTo(1);
        assertThat(v.rows()).extracting(PortfolioValuation.Row::asset).containsExactly("SOL", "AAA");
        assertThat(v.rows().get(1).priced()).isFalse();
        assertThat(v.rows().get(1).allocation()).isNull();
    }

    @Test
    void emptyPortfolioIsZero() {
        PortfolioValuation v = PortfolioValuation.of(List.of(), Map.of());
        assertThat(v.total()).isEqualByComparingTo("0");
        assertThat(v.change24hPercent()).isZero();
        assertThat(v.rows()).isEmpty();
    }
}
