package com.cryptolabs.feed.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/** Small KPI tile: label, big value, coloured sub-line. */
public class StatCard extends Div {

    private final Span value = new Span("—");
    private final Span sub = new Span();

    public StatCard(String label) {
        addClassName("stat-card");
        Span title = new Span(label);
        title.addClassName("stat-label");
        value.addClassName("stat-value");
        sub.addClassName("stat-sub");
        add(title, value, sub);
    }

    public void set(String valueText, String subText, String subClass) {
        value.setText(valueText);
        sub.setText(subText);
        sub.setClassName("stat-sub " + (subClass == null ? "" : subClass));
    }
}
