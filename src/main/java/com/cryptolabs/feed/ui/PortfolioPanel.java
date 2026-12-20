package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.market.MarketUpdate;
import com.cryptolabs.feed.market.Ticker;
import com.cryptolabs.feed.portfolio.Holding;
import com.cryptolabs.feed.portfolio.PortfolioService;
import com.cryptolabs.feed.portfolio.PortfolioService.PortfolioException;
import com.cryptolabs.feed.portfolio.PortfolioValuation;
import com.cryptolabs.feed.portfolio.PortfolioValuation.Row;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The signed-in user's holdings, valued live: total balance, 24h change, and one row per asset.
 * Anonymous visitors see a prompt to sign in instead.
 */
public class PortfolioPanel extends Div {

    private final PortfolioService service;
    private final String username;

    private final StatCard balanceCard = new StatCard("Total balance (" + PortfolioService.QUOTE + ")");
    private final StatCard changeCard = new StatCard("24h change");
    private final StatCard assetsCard = new StatCard("Assets held");
    private final StatCard topCard = new StatCard("Largest holding");

    private final ComboBox<String> asset = new ComboBox<>("Asset");
    private final BigDecimalField quantity = new BigDecimalField("Quantity");
    private final List<Row> rows = new ArrayList<>();
    private final Grid<Row> grid = new Grid<>();
    private final Span empty = new Span("No holdings yet. Add the coins you own above.");

    private List<Holding> holdings = List.of();
    private Map<String, Ticker> tickers = Map.of();

    /** @param username the signed-in user, or empty for an anonymous visitor */
    public PortfolioPanel(PortfolioService service, Optional<String> username, Runnable signIn) {
        this.service = service;
        this.username = username.orElse(null);
        addClassName("portfolio");

        if (this.username == null) {
            Button login = new Button("Sign in", VaadinIcon.SIGN_IN.create(), e -> signIn.run());
            login.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            Div prompt = new Div(new H2("Your portfolio"),
                    new Paragraph("Sign in to track the coins you own and see your total balance at live prices."),
                    login);
            prompt.addClassName("portfolio-signin");
            add(prompt);
            return;
        }

        Div stats = new Div(balanceCard, changeCard, assetsCard, topCard);
        stats.addClassName("stats");
        Div panel = new Div(buildForm(), buildGrid(), empty);
        panel.addClassName("portfolio-panel");
        empty.addClassName("portfolio-empty");
        add(stats, panel);
        reload();
    }

    private Div buildForm() {
        asset.setPlaceholder("BTC");
        asset.setClearButtonVisible(true);
        // typing "eth" should find ETH
        asset.setItems((item, filter) -> item.contains(filter.toUpperCase(Locale.ROOT)),
                new ArrayList<>(service.tradableAssets()));
        quantity.setPlaceholder("0.5");
        quantity.setHelperText("Buy adds this amount to your holding, Sell takes it away.");

        Button buy = new Button("Buy", VaadinIcon.PLUS.create(), e -> trade(true));
        buy.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SUCCESS);
        buy.addClickShortcut(Key.ENTER);
        Button sell = new Button("Sell", VaadinIcon.MINUS.create(), e -> trade(false));
        sell.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_ERROR);

        Div form = new Div(asset, quantity, buy, sell);
        form.addClassName("portfolio-form");
        return form;
    }

    private Grid<Row> buildGrid() {
        grid.addClassName("market-grid");
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
        grid.setItems(new ListDataProvider<>(rows) {
            @Override
            public Object getId(Row row) {
                return row.asset(); // stable across refreshes, so button clicks find their row
            }
        });

        grid.addColumn(LitRenderer.<Row>of(
                        "<div class='pair' style='display:flex;align-items:center'>" + CoinIcon.template()
                                + "<span class='base'>${item.asset}</span></div>")
                        .withProperty("initial", r -> r.asset().substring(0, 1))
                        .withProperty("icon", r -> r.asset().toLowerCase(Locale.ROOT))
                        .withProperty("asset", Row::asset))
                .setHeader("Asset").setComparator(Row::asset).setFlexGrow(1);

        grid.addColumn(r -> PriceFormat.quantity(r.quantity()))
                .setHeader("Quantity").setComparator(Row::quantity)
                .setTextAlign(ColumnTextAlign.END).setFlexGrow(1);

        grid.addColumn(LitRenderer.<Row>of("<span class='muted'>${item.text}</span>")
                        .withProperty("text", r -> PriceFormat.price(r.price())))
                .setHeader("Price").setComparator(Comparator.comparing(Row::price, Comparator.nullsFirst(Comparator.naturalOrder())))
                .setTextAlign(ColumnTextAlign.END).setFlexGrow(1);

        grid.addColumn(LitRenderer.<Row>of("<span class='price'>${item.text}</span>")
                        .withProperty("text", r -> PriceFormat.money(r.value())))
                .setHeader("Value").setComparator(Comparator.comparing(Row::value, Comparator.nullsFirst(Comparator.naturalOrder())))
                .setTextAlign(ColumnTextAlign.END).setFlexGrow(1);

        grid.addColumn(LitRenderer.<Row>of("<span class='change ${item.cls}'>${item.chg}</span>")
                        .withProperty("chg", r -> r.priced() ? PriceFormat.percent(r.changePercent()) : "—")
                        .withProperty("cls", r -> r.priced() ? PriceFormat.changeClass(r.changePercent()) : "flat"))
                .setHeader("24h").setComparator(Row::changePercent)
                .setTextAlign(ColumnTextAlign.END).setWidth("110px").setFlexGrow(0);

        grid.addColumn(LitRenderer.<Row>of(
                        "<div class='alloc'><div class='alloc-bar' style='width:${item.pct}%'></div>"
                                + "<span>${item.text}</span></div>")
                        .withProperty("pct", r -> r.allocation() == null ? 0 : Math.round(r.allocation()))
                        .withProperty("text", r -> r.allocation() == null ? "—"
                                : String.format(Locale.US, "%.1f%%", r.allocation())))
                .setHeader("Allocation").setComparator(Comparator.comparing(Row::allocation, Comparator.nullsFirst(Comparator.naturalOrder())))
                .setWidth("160px").setFlexGrow(0);

        // Rendered in the grid template (not as components), so the once-a-second refresh doesn't
        // rebuild the buttons under the mouse
        grid.addColumn(LitRenderer.<Row>of(
                        "<div class='row-actions'>"
                                + "<vaadin-button theme='small primary success' @click=${buy}>Buy</vaadin-button>"
                                + "<vaadin-button theme='small primary error' @click=${sell}>Sell</vaadin-button>"
                                + "</div>")
                        .withFunction("buy", r -> openTrade(r, true))
                        .withFunction("sell", r -> openTrade(r, false)))
                .setWidth("150px").setFlexGrow(0);
        return grid;
    }

    /** Called by the dashboard on every market snapshot (once per second). */
    public void update(MarketUpdate update) {
        if (username == null) {
            return;
        }
        Map<String, Ticker> bySymbol = new HashMap<>();
        for (Ticker t : update.tickers()) {
            bySymbol.put(t.symbol(), t);
        }
        tickers = bySymbol;
        render();
    }

    /** Buy/Sell from the form above the grid. */
    private void trade(boolean buy) {
        if (execute(buy, asset.getValue(), quantity.getValue())) {
            asset.clear();
            quantity.clear();
        }
    }

    /** Runs a trade and reports the outcome; returns whether it succeeded. */
    private boolean execute(boolean buy, String code, BigDecimal amount) {
        String text = amount == null ? "" : PriceFormat.quantity(amount);
        String message;
        try {
            if (buy) {
                service.buy(username, code, amount);
                message = "Bought " + text + " " + code;
            } else {
                BigDecimal left = service.sell(username, code, amount);
                message = "Sold " + text + " " + code
                        + (left.signum() == 0 ? ", holding closed" : ", " + PriceFormat.quantity(left) + " left");
            }
        } catch (PortfolioException ex) {
            Notification.show(ex.getMessage(), 4000, Notification.Position.TOP_CENTER)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
            return false;
        }
        Notification.show(message, 3000, Notification.Position.BOTTOM_END)
                .addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        reload();
        return true;
    }

    /** Dialog to buy or sell more of one held asset, opened from its grid row. */
    private void openTrade(Row row, boolean buy) {
        String code = row.asset();
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle((buy ? "Buy " : "Sell ") + code);
        dialog.addClassName("trade-dialog");

        Span held = new Span("You hold " + PriceFormat.quantity(row.quantity()) + " " + code);
        Span price = new Span(row.priced()
                ? "Price " + PriceFormat.price(row.price()) + " " + PortfolioService.QUOTE : "Waiting for a price");
        held.addClassName("muted");
        price.addClassName("muted");

        BigDecimalField amount = new BigDecimalField("Quantity");
        amount.setWidthFull();
        amount.setAutofocus(true);
        amount.setValueChangeMode(ValueChangeMode.EAGER);
        Span estimate = new Span();
        estimate.addClassName("trade-estimate");
        amount.addValueChangeListener(e -> estimate.setText(
                e.getValue() == null || !row.priced() ? ""
                        : "≈ " + PriceFormat.money(e.getValue().multiply(row.price())) + " " + PortfolioService.QUOTE));
        if (!buy) {
            Button max = new Button("Max", e -> amount.setValue(row.quantity().stripTrailingZeros()));
            max.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            amount.setSuffixComponent(max);
        }

        Div body = new Div(held, price, amount, estimate);
        body.addClassName("trade-body");
        dialog.add(body);

        Button confirm = new Button(buy ? "Buy" : "Sell", e -> {
            if (execute(buy, code, amount.getValue())) {
                dialog.close();
            }
        });
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY, buy ? ButtonVariant.LUMO_SUCCESS : ButtonVariant.LUMO_ERROR);
        confirm.addClickShortcut(Key.ENTER).listenOn(dialog);
        Button cancel = new Button("Cancel", e -> dialog.close());
        dialog.getFooter().add(cancel, confirm);
        dialog.open();
    }

    private void reload() {
        holdings = service.holdings(username);
        render();
    }

    private void render() {
        PortfolioValuation v = PortfolioValuation.of(holdings, tickers);
        rows.clear();
        rows.addAll(v.rows());
        grid.getDataProvider().refreshAll();
        empty.setVisible(rows.isEmpty());
        grid.setVisible(!rows.isEmpty());

        String waiting = v.unpriced() > 0 ? v.unpriced() + " waiting for price" : "";
        balanceCard.set(PriceFormat.money(v.total()), waiting.isEmpty() ? "at live prices" : waiting, "");
        String cls = PriceFormat.changeClass(v.change24h().signum());
        changeCard.set(PriceFormat.signedMoney(v.change24h()), PriceFormat.percent(v.change24hPercent()), cls);
        assetsCard.set(String.valueOf(holdings.size()), holdings.size() == 1 ? "coin" : "coins", "");
        v.rows().stream().filter(r -> r.allocation() != null).findFirst().ifPresentOrElse(
                top -> topCard.set(top.asset(), String.format(Locale.US, "%.1f%% of balance", top.allocation()), ""),
                () -> topCard.set("—", "", ""));
    }
}
