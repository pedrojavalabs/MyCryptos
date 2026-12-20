package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.market.Ticker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Right-hand panel: big price, live area chart and 24h stats for the selected pair. */
public class MarketDetail extends Div {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private final Div empty = new Div();
    private final Div content = new Div();

    private final Span pair = new Span();
    private final Span price = new Span();
    private final Span change = new Span();
    private final Span window = new Span();
    private final Span chartMax = new Span();
    private final Span chartMin = new Span();
    private final Div chart = new Div();

    private final Span open = new Span();
    private final Span high = new Span();
    private final Span low = new Span();
    private final Span baseVolume = new Span();
    private final Span quoteVolume = new Span();
    private final Span updated = new Span();

    public MarketDetail() {
        addClassName("detail");

        empty.addClassName("detail-empty");
        empty.setText("Select a pair to see its live chart");

        pair.addClassName("detail-pair");
        price.addClassName("detail-price");
        change.addClassName("change");
        window.addClassName("detail-window");
        chart.addClassName("detail-chart-wrap");
        chartMax.addClassNames("chart-label", "max");
        chartMin.addClassNames("chart-label", "min");

        Div head = new Div(pair, new Div(price, change));
        head.addClassName("detail-head");

        Div chartBox = new Div(chart, chartMax, chartMin);
        chartBox.addClassName("detail-chart-box");

        Div stats = new Div(
                kv("Open 24h", open), kv("High 24h", high), kv("Low 24h", low),
                kv("Volume (base)", baseVolume), kv("Volume (quote)", quoteVolume), kv("Last tick", updated));
        stats.addClassName("kv-grid");

        content.add(head, window, chartBox, stats);
        content.setVisible(false);
        add(empty, content);
    }

    private static Div kv(String label, Span value) {
        Span l = new Span(label);
        l.addClassName("kv-label");
        value.addClassName("kv-value");
        Div d = new Div(l, value);
        d.addClassName("kv");
        return d;
    }

    public void show(MarketRow row, double[] history, Duration historyWindow) {
        if (row == null) {
            empty.setVisible(true);
            content.setVisible(false);
            return;
        }
        empty.setVisible(false);
        content.setVisible(true);

        Ticker t = row.ticker();
        pair.setText(row.base() + " / " + row.quote());
        price.setText(PriceFormat.price(t.price()));
        price.setClassName("detail-price " + row.tickClass());
        change.setText(PriceFormat.percent(t.changePercent()));
        change.setClassName("change " + PriceFormat.changeClass(t.changePercent()));
        window.setText("Live price · rolling " + historyWindow.toMinutes() + "-minute window");

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double v : history) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        boolean hasData = history.length > 1;
        chartMax.setText(hasData ? PriceFormat.price(java.math.BigDecimal.valueOf(max)) : "");
        chartMin.setText(hasData ? PriceFormat.price(java.math.BigDecimal.valueOf(min)) : "");

        String color = hasData && history[history.length - 1] < history[0] ? "var(--cf-down)" : "var(--cf-up)";
        // Generated from numbers only — no user input reaches innerHTML.
        chart.getElement().setProperty("innerHTML", SvgCharts.areaChart(history, 600, 220, color));

        open.setText(PriceFormat.price(t.open()));
        high.setText(PriceFormat.price(t.high()));
        low.setText(PriceFormat.price(t.low()));
        baseVolume.setText(PriceFormat.compact(t.baseVolume()) + " " + row.base());
        quoteVolume.setText(PriceFormat.compact(t.quoteVolume()) + " " + row.quote());
        updated.setText(TIME.format(t.eventTime()));
    }
}
