package com.cryptolabs.feed.market;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PriceHistoryTest {

    @Test
    void keepsNewestValuesInOrder() {
        PriceHistory h = new PriceHistory(3);
        h.add(1);
        h.add(2);
        assertThat(h.toArray()).containsExactly(1, 2);

        h.add(3);
        h.add(4);
        h.add(5);
        assertThat(h.toArray()).containsExactly(3, 4, 5);
    }
}
