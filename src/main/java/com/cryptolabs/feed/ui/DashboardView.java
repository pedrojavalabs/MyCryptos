package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.market.MarketUpdate;
import com.cryptolabs.feed.market.Ticker;
import com.cryptolabs.feed.market.TickerService;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Route("")
@PermitAll
@PageTitle("Live Crypto Feed · My Cryptos")
public class DashboardView extends Div {

    private static final String FAVORITES_KEY = "cryptofeed.favorites";
    private static final String SPLIT_KEY = "cryptofeed.splitPosition";
    private static final double DEFAULT_SPLIT = 70;
    /** Coin icon size in the grid; keep in sync with .coin in styles.css. */
    static final int COIN_ICON_PX = 22;
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private final TickerService service;
    private final AuthenticationContext auth;

    private final Map<String, MarketRow> rows = new LinkedHashMap<>();
    private final ListDataProvider<MarketRow> dataProvider = new ListDataProvider<>(rows.values());
    private final Grid<MarketRow> grid = new Grid<>();

    private final Span status = new Span();
    private final Span lastUpdate = new Span();
    private final StatCard pairsCard = new StatCard("Pairs tracked");
    private final StatCard gainerCard = new StatCard("Top gainer 24h");
    private final StatCard loserCard = new StatCard("Top loser 24h");
    private final StatCard breadthCard = new StatCard("Market breadth");
    private final MarketDetail detail = new MarketDetail();
    private final TextField search = new TextField();
    private final Checkbox watchlistOnly = new Checkbox("Watchlist only");

    private Runnable unsubscribe;
    private boolean autoSelected;

    public DashboardView(TickerService service, AuthenticationContext auth) {
        this.service = service;
        this.auth = auth;
        addClassName("dashboard");

        add(buildHeader(), buildStats(), buildBody(), buildFooter());
        configureGrid();
    }

    // ---------------------------------------------------------------- layout

    private Div buildHeader() {
        Icon logo = VaadinIcon.LINE_CHART.create();
        logo.addClassName("logo");
        H1 title = new H1("My Cryptos");
        Span subtitle = new Span("Live Crypto Feed");
        subtitle.addClassName("subtitle");
        Div brand = new Div(logo, title, subtitle);
        brand.addClassName("brand");

        lastUpdate.addClassName("last-update");
        Span user = new Span(VaadinIcon.USER.create(), new Span(auth.getPrincipalName().orElse("")));
        user.addClassName("user-name");
        Button logout = new Button("Sign out", VaadinIcon.SIGN_OUT.create(), e -> auth.logout());
        logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        Div right = new Div(lastUpdate, status, user, logout);
        right.addClassName("header-right");

        Div header = new Div(brand, right);
        header.addClassName("header");
        return header;
    }

    private Div buildFooter() {
        Span label = new Span("Powered by JavaLabs");
        label.addClassName("footer-label");
        // Served from src/main/resources/META-INF/resources/images
        Image logo = new Image("images/javalabs.webp", "JavaLabs logo");
        logo.addClassName("footer-logo");
        Div footer = new Div(label, logo);
        footer.addClassName("footer");
        return footer;
    }

    private Div buildStats() {
        Div stats = new Div(pairsCard, gainerCard, loserCard, breadthCard);
        stats.addClassName("stats");
        return stats;
    }

    private SplitLayout buildBody() {
        search.setPlaceholder("Search pair…");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setClearButtonVisible(true);
        search.setValueChangeMode(ValueChangeMode.EAGER);
        search.addValueChangeListener(e -> applyFilter());
        watchlistOnly.addValueChangeListener(e -> applyFilter());

        Div toolbar = new Div(search, watchlistOnly);
        toolbar.addClassName("toolbar");

        Div market = new Div(toolbar, grid);
        market.addClassName("market");

        // Drag the splitter to resize the pair list against the detail panel. The position
        // is kept in the HTTP session, so it survives reloads and applies to every tab.
        SplitLayout body = new SplitLayout(market, detail);
        body.addClassName("body");
        Double saved = (Double) VaadinSession.getCurrent().getAttribute(SPLIT_KEY);
        body.setSplitterPosition(saved != null ? saved : DEFAULT_SPLIT);
        body.addSplitterDragendListener(e -> {
            Double position = body.getSplitterPosition();
            if (position != null) {
                VaadinSession.getCurrent().setAttribute(SPLIT_KEY, position);
            }
        });
        return body;
    }

    private void configureGrid() {
        grid.addClassName("market-grid");
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
        grid.setItems(dataProvider);

        grid.addColumn(LitRenderer.<MarketRow>of(
                        "<vaadin-icon class='star ${item.favCls}' icon='${item.icon}' "
                                + "title='Add to watchlist' @click=${toggle}></vaadin-icon>")
                        .withProperty("icon", r -> r.isFavorite() ? "vaadin:star" : "vaadin:star-o")
                        .withProperty("favCls", r -> r.isFavorite() ? "on" : "")
                        .withFunction("toggle", this::toggleFavorite))
                .setWidth("52px").setFlexGrow(0);

        // Coin icons are bundled under META-INF/resources/coins/<base>.png. The layout is set inline
        // as well as in styles.css, so the icon is sized and centred even before the theme loads.
        // The letter badge is hidden until the image fails to load. The grid reuses row elements
        // while scrolling, so onload/onerror swap them back and forth on every src change.
        String px = COIN_ICON_PX + "px";
        grid.addColumn(LitRenderer.<MarketRow>of(
                        "<div class='pair' style='display:flex;align-items:center'>"
                                + "<span class='coin' style='display:inline-flex;align-items:center;justify-content:center;"
                                + "flex:0 0 " + px + ";width:" + px + ";height:" + px + ";margin-right:var(--lumo-space-s,8px)'>"
                                + "<img src='coins/${item.icon}.png' alt='' width='" + COIN_ICON_PX + "' height='" + COIN_ICON_PX + "'"
                                + " style='display:block;width:" + px + ";height:" + px + ";border-radius:50%;object-fit:contain'"
                                + " onerror=\"this.style.display='none';this.nextElementSibling.style.display='flex'\""
                                + " onload=\"this.style.display='block';this.nextElementSibling.style.display='none'\">"
                                + "<span class='coin-fallback' style='display:none;width:" + px + ";height:" + px + "'>"
                                + "${item.initial}</span></span>"
                                + "<span class='base'>${item.base}</span>"
                                + "<span class='quote'>/${item.quote}</span></div>")
                        .withProperty("initial", r -> r.base().substring(0, 1))
                        .withProperty("icon", r -> r.base().toLowerCase(Locale.ROOT))
                        .withProperty("base", MarketRow::base)
                        .withProperty("quote", MarketRow::quote))
                .setHeader("Pair").setComparator(MarketRow::symbol).setFlexGrow(1);

        grid.addColumn(LitRenderer.<MarketRow>of("<span class='price ${item.tick}'>${item.price}</span>")
                        .withProperty("price", r -> PriceFormat.price(r.price()))
                        .withProperty("tick", MarketRow::tickClass))
                .setHeader("Price").setComparator(MarketRow::price)
                .setTextAlign(ColumnTextAlign.END).setFlexGrow(1);

        grid.addColumn(LitRenderer.<MarketRow>of("<span class='change ${item.cls}'>${item.chg}</span>")
                        .withProperty("chg", r -> PriceFormat.percent(r.changePercent()))
                        .withProperty("cls", r -> PriceFormat.changeClass(r.changePercent())))
                .setHeader("24h").setComparator(MarketRow::changePercent)
                .setTextAlign(ColumnTextAlign.END).setWidth("110px").setFlexGrow(0);

        grid.addColumn(muted(r -> PriceFormat.price(r.ticker().high())))
                .setHeader("High").setComparator(r -> r.ticker().high())
                .setTextAlign(ColumnTextAlign.END);

        grid.addColumn(muted(r -> PriceFormat.price(r.ticker().low())))
                .setHeader("Low").setComparator(r -> r.ticker().low())
                .setTextAlign(ColumnTextAlign.END);

        grid.addColumn(r -> PriceFormat.compact(r.ticker().quoteVolume()))
                .setHeader("Volume").setComparator(r -> r.ticker().quoteVolume())
                .setTextAlign(ColumnTextAlign.END);

        grid.addColumn(LitRenderer.<MarketRow>of(
                        "<svg class='spark' width='110' height='32' viewBox='0 0 110 32'>"
                                + "<polyline points='${item.points}' fill='none' stroke='${item.color}' "
                                + "stroke-width='1.5' stroke-linejoin='round'></polyline></svg>")
                        .withProperty("points", MarketRow::sparkline)
                        .withProperty("color", MarketRow::sparkColor))
                .setHeader("Trend").setWidth("140px").setFlexGrow(0);

        grid.asSingleSelect().addValueChangeListener(e -> showDetail(e.getValue()));
    }

    private static LitRenderer<MarketRow> muted(ValueProvider<MarketRow, String> text) {
        return LitRenderer.<MarketRow>of("<span class='muted'>${item.text}</span>").withProperty("text", text);
    }

    // ---------------------------------------------------------------- live updates

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        UI ui = event.getUI();
        apply(service.currentUpdate());
        unsubscribe = service.subscribe(update -> ui.access(() -> apply(update)));
    }

    @Override
    protected void onDetach(DetachEvent event) {
        if (unsubscribe != null) {
            unsubscribe.run();
            unsubscribe = null;
        }
        super.onDetach(event);
    }

    private void apply(MarketUpdate update) {
        Set<String> favorites = favorites();
        for (Ticker t : update.tickers()) {
            MarketRow row = rows.computeIfAbsent(t.symbol(), s -> {
                MarketRow r = new MarketRow(t);
                r.setFavorite(favorites.contains(s));
                return r;
            });
            row.apply(t, service.history(t.symbol()));
        }
        dataProvider.refreshAll();

        status.setText(update.status().label() + " · " + update.provider());
        status.getElement().setAttribute("theme", "badge pill " + update.status().badgeTheme());
        status.getElement().setAttribute("title", update.statusDetail());
        lastUpdate.setText(update.lastTickAt() == null ? "Waiting for data…"
                : "Last tick " + TIME.format(update.lastTickAt()));

        updateStats();

        if (!autoSelected && !rows.isEmpty()) {
            autoSelected = true;
            grid.select(rows.values().iterator().next());
        } else {
            showDetail(grid.asSingleSelect().getValue());
        }
    }

    private void updateStats() {
        if (rows.isEmpty()) {
            return;
        }
        pairsCard.set(String.valueOf(rows.size()), favorites().size() + " on watchlist", "");

        MarketRow top = rows.values().stream().max(Comparator.comparingDouble(MarketRow::changePercent)).orElseThrow();
        MarketRow bottom = rows.values().stream().min(Comparator.comparingDouble(MarketRow::changePercent)).orElseThrow();
        gainerCard.set(top.base(), PriceFormat.percent(top.changePercent()), PriceFormat.changeClass(top.changePercent()));
        loserCard.set(bottom.base(), PriceFormat.percent(bottom.changePercent()),
                PriceFormat.changeClass(bottom.changePercent()));

        long up = rows.values().stream().filter(r -> r.changePercent() > 0).count();
        long down = rows.values().stream().filter(r -> r.changePercent() < 0).count();
        breadthCard.set(up + " ▲  " + down + " ▼", up >= down ? "Risk-on" : "Risk-off", up >= down ? "up" : "down");
    }

    private void showDetail(MarketRow row) {
        detail.show(row, row == null ? new double[0] : service.history(row.symbol()), service.historyWindow());
    }

    // ---------------------------------------------------------------- filter & watchlist

    private void applyFilter() {
        String query = search.getValue().trim().toUpperCase(Locale.ROOT);
        boolean favOnly = watchlistOnly.getValue();
        dataProvider.setFilter(r -> (query.isEmpty() || r.symbol().contains(query))
                && (!favOnly || r.isFavorite()));
    }

    private void toggleFavorite(MarketRow row) {
        row.setFavorite(!row.isFavorite());
        if (row.isFavorite()) {
            favorites().add(row.symbol());
        } else {
            favorites().remove(row.symbol());
        }
        dataProvider.refreshAll();
        updateStats();
    }

    /** Watchlist lives in the HTTP session, shared by all tabs of the same user. */
    @SuppressWarnings("unchecked")
    private Set<String> favorites() {
        VaadinSession session = VaadinSession.getCurrent();
        Set<String> favorites = (Set<String>) session.getAttribute(FAVORITES_KEY);
        if (favorites == null) {
            favorites = ConcurrentHashMap.newKeySet();
            session.setAttribute(FAVORITES_KEY, favorites);
        }
        return favorites;
    }
}
