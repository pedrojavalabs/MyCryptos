package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.market.MarketUpdate;
import com.cryptolabs.feed.market.Ticker;
import com.cryptolabs.feed.market.TickerService;
import com.cryptolabs.feed.portfolio.PortfolioService;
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
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.security.AuthenticationContext;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Route("")
@AnonymousAllowed // the live feed is the public landing page; signing in is optional
@PageTitle("Live Crypto Feed · My Cryptos")
public class DashboardView extends Div {

    private static final String FAVORITES_KEY = "cryptofeed.favorites";
    private static final String SPLIT_KEY = "cryptofeed.splitPosition";
    private static final double DEFAULT_SPLIT = 70;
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

    private final Div marketTab = new Div();
    private final PortfolioPanel portfolio;

    private Runnable unsubscribe;
    private boolean autoSelected;

    public DashboardView(TickerService service, AuthenticationContext auth, PortfolioService portfolioService) {
        this.service = service;
        this.auth = auth;
        this.portfolio = new PortfolioPanel(portfolioService, auth.getPrincipalName(),
                () -> getUI().ifPresent(ui -> ui.navigate(LoginView.class)));
        addClassName("dashboard");

        marketTab.addClassName("tab-content");
        marketTab.add(buildStats(), buildBody());
        portfolio.addClassName("tab-content");
        portfolio.setVisible(false);

        add(buildHeader(), buildTabs(), marketTab, portfolio, buildFooter());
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
        Div right = new Div(lastUpdate, status, buildAccount());
        right.addClassName("header-right");

        Div header = new Div(brand, right);
        header.addClassName("header");
        return header;
    }

    private Tabs buildTabs() {
        Tab market = new Tab(VaadinIcon.LINE_CHART.create(), new Span("Market"));
        Tab portfolioTab = new Tab(VaadinIcon.WALLET.create(), new Span("Portfolio"));
        Tabs tabs = new Tabs(market, portfolioTab);
        tabs.addClassName("main-tabs");
        tabs.addSelectedChangeListener(e -> {
            boolean showPortfolio = e.getSelectedTab() == portfolioTab;
            marketTab.setVisible(!showPortfolio);
            portfolio.setVisible(showPortfolio);
        });
        return tabs;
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

    /** Username and "Sign out" when signed in, otherwise a "Sign in" button. */
    private Div buildAccount() {
        Div account = new Div();
        account.addClassName("account");
        auth.getPrincipalName().ifPresentOrElse(name -> {
            Button user = new Button(name, VaadinIcon.USER.create(),
                    e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(ProfileView.class)));
            user.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            user.addClassName("user-name");
            user.setTooltipText("Your profile");
            Button logout = new Button("Sign out", VaadinIcon.SIGN_OUT.create(), e -> auth.logout());
            logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            account.add(user, logout);
        }, () -> {
            Button login = new Button("Sign in", VaadinIcon.SIGN_IN.create(),
                    e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(LoginView.class)));
            login.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
            account.add(login);
        });
        return account;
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

        grid.addColumn(LitRenderer.<MarketRow>of(
                        "<div class='pair' style='display:flex;align-items:center'>" + CoinIcon.template()
                                + "<span class='base'>${item.base}</span>"
                                + "<span class='quote'>/${item.quote}</span></div>")
                        .withProperty("initial", r -> r.base().substring(0, 1))
                        .withProperty("icon", r -> CoinIcon.src(r.base()))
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
        portfolio.update(update);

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
