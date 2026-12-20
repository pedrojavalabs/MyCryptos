package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.market.Ticker;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Mutable per-session grid row. Identity is the symbol, so grid selection and
 * scroll position survive the once-per-second refresh.
 */
public final class MarketRow {

    static final int SPARK_W = 110;
    static final int SPARK_H = 32;

    private final String symbol;
    private final String base;
    private final String quote;
    private Ticker ticker;
    private int direction;
    private String sparkline = "";
    private boolean favorite;

    public MarketRow(Ticker first) {
        this.symbol = first.symbol();
        this.base = first.base();
        this.quote = first.quote();
        this.ticker = first;
    }

    public void apply(Ticker next, double[] history) {
        int cmp = next.price().compareTo(ticker.price());
        if (cmp != 0) {
            direction = cmp;
        }
        ticker = next;
        sparkline = SvgCharts.sparklinePoints(history, SPARK_W, SPARK_H, 3);
    }

    public String symbol() {
        return symbol;
    }

    public String base() {
        return base;
    }

    public String quote() {
        return quote;
    }

    public Ticker ticker() {
        return ticker;
    }

    public BigDecimal price() {
        return ticker.price();
    }

    public double changePercent() {
        return ticker.changePercent();
    }

    /** "up" / "down" depending on the last price move, for the tick colour. */
    public String tickClass() {
        return direction > 0 ? "up" : direction < 0 ? "down" : "";
    }

    public String sparkline() {
        return sparkline;
    }

    public String sparkColor() {
        return changePercent() >= 0 ? "var(--cf-up)" : "var(--cf-down)";
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MarketRow other && symbol.equals(other.symbol);
    }

    @Override
    public int hashCode() {
        return Objects.hash(symbol);
    }
}
