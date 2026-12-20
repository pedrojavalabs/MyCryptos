package com.cryptolabs.feed.market;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class BinanceMessageParserTest {

    private final BinanceMessageParser parser = new BinanceMessageParser();

    @Test
    void parsesCombinedStreamMiniTicker() {
        String json = """
                {"stream":"btcusdt@miniTicker","data":{"e":"24hrMiniTicker","E":1734600000000,
                 "s":"BTCUSDT","c":"101000.50","o":"100000.00","h":"102000.00","l":"99000.00",
                 "v":"12345.6","q":"1234567890.12"}}
                """;

        Ticker t = parser.parse(json).orElseThrow();

        assertThat(t.symbol()).isEqualTo("BTCUSDT");
        assertThat(t.price()).isEqualByComparingTo(new BigDecimal("101000.50"));
        assertThat(t.changePercent()).isCloseTo(1.0005, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(t.base()).isEqualTo("BTC");
        assertThat(t.quote()).isEqualTo("USDT");
    }

    @Test
    void ignoresOtherEventsAndGarbage() {
        assertThat(parser.parse("{\"result\":null,\"id\":1}")).isEmpty();
        assertThat(parser.parse("not json")).isEmpty();
        assertThat(parser.parse("{\"e\":\"24hrMiniTicker\",\"s\":\"X\"}")).isEmpty();
    }
}
