package com.cryptolabs.feed.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PriceFormatTest {

    @Test
    void scalesDecimalsToMagnitude() {
        assertThat(PriceFormat.price(new BigDecimal("97012.551"))).isEqualTo("97,012.55");
        assertThat(PriceFormat.price(new BigDecimal("3.45123"))).isEqualTo("3.4512");
        assertThat(PriceFormat.price(new BigDecimal("0.0000183412"))).isEqualTo("0.00001834");
    }

    @Test
    void formatsPercentAndVolume() {
        assertThat(PriceFormat.percent(1.234)).isEqualTo("+1.23%");
        assertThat(PriceFormat.percent(-0.5)).isEqualTo("-0.50%");
        assertThat(PriceFormat.compact(new BigDecimal("1234567890"))).isEqualTo("1.23B");
        assertThat(PriceFormat.compact(new BigDecimal("45600000"))).isEqualTo("45.6M");
    }

    @Test
    void sparklineSpansFullWidth() {
        String pts = SvgCharts.sparklinePoints(new double[] {1, 2, 3}, 100, 30, 0);
        assertThat(pts).isEqualTo("0.0,30.0 50.0,15.0 100.0,0.0");
    }
}
