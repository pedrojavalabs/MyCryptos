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
        quantity.setHelperText("The amount you own. Saving an asset you already hold replaces its quantity.");

        Button save = new Button("Save holding", VaadinIcon.CHECK.create(), e -> save());
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.addClickShortcut(Key.ENTER);

        Div form = new Div(asset, quantity, save);
        form.addClassName("portfolio-form");
        return form;
    }

    private Grid<Row> buildGrid() {
        grid.addClassName("market-grid");
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
        grid.setItems(new ListDataProvider<>(rows));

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

        grid.addComponentColumn(r -> {
            Button edit = new Button(VaadinIcon.EDIT.create(), e -> {
                asset.setValue(r.asset());
                quantity.setValue(r.quantity().stripTrailingZeros());
                quantity.focus();
            });
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
            edit.setTooltipText("Edit quantity");
            Button remove = new Button(VaadinIcon.TRASH.create(), e -> remove(r.asset()));
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR);
            remove.setTooltipText("Remove " + r.asset());
            Div actions = new Div(edit, remove);
            actions.addClassName("row-actions");
            return actions;
        }).setWidth("96px").setFlexGrow(0);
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

    private void save() {
        try {
            service.setQuantity(username, asset.getValue(), quantity.getValue());
        } catch (PortfolioException ex) {
            Notification.show(ex.getMessage(), 4000, Notification.Position.TOP_CENTER)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
            return;
        }
        Notification.show("Saved " + asset.getValue(), 2000, Notification.Position.BOTTOM_END)
                .addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        asset.clear();
        quantity.clear();
        reload();
    }

    private void remove(String code) {
        service.remove(username, code);
        Notification.show("Removed " + code, 2000, Notification.Position.BOTTOM_END);
        reload();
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
