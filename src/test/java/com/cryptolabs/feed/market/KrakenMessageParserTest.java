package com.cryptolabs.feed.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

class KrakenMessageParserTest {

    private final KrakenMessageParser parser = new KrakenMessageParser();

    @Test
    void parsesTickerUpdate() {
        String json = """
                {"channel":"ticker","type":"update","data":[{"symbol":"BTC/EUR","bid":101000.4,"bid_qty":0.5,
                 "ask":101000.6,"ask_qty":0.2,"last":101000.5,"volume":1234.5,"vwap":100500.0,
                 "low":99000.0,"high":102000.0,"change":1000.5,"change_pct":1.0,"trades":12,
                 "timestamp":"2026-12-21T19:04:18.019898Z"}]}
                """;

        List<Ticker> tickers = parser.parse(json);

        assertThat(tickers).hasSize(1);
        Ticker t = tickers.get(0);
        assertThat(t.symbol()).isEqualTo("BTCEUR");
        assertThat(t.base()).isEqualTo("BTC");
        assertThat(t.quote()).isEqualTo("EUR");
        assertThat(t.price()).isEqualByComparingTo(new BigDecimal("101000.5"));
        assertThat(t.open()).isEqualByComparingTo(new BigDecimal("100000.0"));
        assertThat(t.high()).isEqualByComparingTo(new BigDecimal("102000.0"));
        assertThat(t.low()).isEqualByComparingTo(new BigDecimal("99000.0"));
        assertThat(t.baseVolume()).isEqualByComparingTo(new BigDecimal("1234.5"));
        assertThat(t.quoteVolume()).isEqualByComparingTo(new BigDecimal("124067250.00"));
        assertThat(t.changePercent()).isCloseTo(1.0005, Offset.offset(1e-6));
        assertThat(t.eventTime()).isEqualTo(Instant.parse("2026-12-21T19:04:18.019898Z"));
    }

    @Test
    void keepsSmallPricesExact() {
        String json = """
                {"channel":"ticker","type":"snapshot","data":[
                 {"symbol":"PEPE/EUR","last":0.00000412,"volume":1.0E9,"vwap":0.0000041,
                  "low":0.000004,"high":0.0000042,"change":-0.00000003},
                 {"symbol":"ETH/EUR","last":3000,"volume":10,"vwap":2990,"low":2900,"high":3100,"change":-50}]}
                """;

        List<Ticker> tickers = parser.parse(json);

        assertThat(tickers).extracting(Ticker::symbol).containsExactly("PEPEEUR", "ETHEUR");
        assertThat(tickers.get(0).price()).isEqualByComparingTo(new BigDecimal("0.00000412"));
        assertThat(tickers.get(0).open()).isEqualByComparingTo(new BigDecimal("0.00000415"));
        assertThat(tickers.get(0).eventTime()).isNotNull();
    }

    @Test
    void ignoresOtherMessagesAndGarbage() {
        assertThat(parser.parse("{\"channel\":\"heartbeat\"}")).isEmpty();
        assertThat(parser.parse("{\"method\":\"subscribe\",\"success\":true,\"result\":{\"channel\":\"ticker\"}}"))
                .isEmpty();
        assertThat(parser.parse("not json")).isEmpty();
        assertThat(parser.parse("{\"channel\":\"ticker\",\"data\":[{\"symbol\":\"X/EUR\"}]}")).isEmpty();
    }

    @Test
    void convertsSymbols() {
        assertThat(KrakenMessageParser.toKrakenSymbol("BTCEUR")).isEqualTo("BTC/EUR");
        assertThat(KrakenMessageParser.toKrakenSymbol("1INCHEUR")).isEqualTo("1INCH/EUR");
        assertThat(KrakenMessageParser.toKrakenSymbol("ETH/EUR")).isEqualTo("ETH/EUR");
        assertThat(KrakenMessageParser.toAppSymbol("DOGE/EUR")).isEqualTo("DOGEEUR");
        assertThatThrownBy(() -> KrakenMessageParser.toKrakenSymbol("FOO")).isInstanceOf(IllegalArgumentException.class);
    }
}
