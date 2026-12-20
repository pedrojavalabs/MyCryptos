package com.cryptolabs.feed.portfolio;

import com.cryptolabs.feed.market.Ticker;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Values holdings at live prices. The 24h change uses each pair's price 24h ago (the ticker's
 * open), so it shows what the same quantities were worth a day earlier.
 */
public record PortfolioValuation(List<Row> rows, BigDecimal total, BigDecimal change24h, double change24hPercent,
                                 int unpriced) {

    /** One holding. {@code price}, {@code value} and {@code allocation} are null until its first tick. */
    public record Row(String asset, BigDecimal quantity, BigDecimal price, BigDecimal value,
                      double changePercent, Double allocation) {

        public boolean priced() {
            return price != null;
        }
    }

    public static PortfolioValuation of(List<Holding> holdings, Map<String, Ticker> tickersBySymbol) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal dayAgo = BigDecimal.ZERO;
        int unpriced = 0;
        List<BigDecimal[]> priced = new ArrayList<>(); // [price, value] per holding, null if unpriced
        for (Holding h : holdings) {
            Ticker t = tickersBySymbol.get(h.getAsset() + PortfolioService.QUOTE);
            if (t == null) {
                priced.add(null);
                unpriced++;
                continue;
            }
            BigDecimal value = h.getQuantity().multiply(t.price());
            BigDecimal open = t.open() != null && t.open().signum() > 0 ? t.open() : t.price();
            total = total.add(value);
            dayAgo = dayAgo.add(h.getQuantity().multiply(open));
            priced.add(new BigDecimal[] {t.price(), value});
        }

        List<Row> rows = new ArrayList<>(holdings.size());
        for (int i = 0; i < holdings.size(); i++) {
            Holding h = holdings.get(i);
            BigDecimal[] pv = priced.get(i);
            if (pv == null) {
                rows.add(new Row(h.getAsset(), h.getQuantity(), null, null, 0, null));
            } else {
                Ticker t = tickersBySymbol.get(h.getAsset() + PortfolioService.QUOTE);
                Double allocation = total.signum() == 0 ? null
                        : pv[1].divide(total, MathContext.DECIMAL64).doubleValue() * 100;
                rows.add(new Row(h.getAsset(), h.getQuantity(), pv[0], pv[1], t.changePercent(), allocation));
            }
        }
        // largest position first; holdings without a price yet go last
        rows.sort(Comparator.comparing(Row::value, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Row::asset));

        BigDecimal change = total.subtract(dayAgo);
        double changePercent = dayAgo.signum() == 0 ? 0
                : change.divide(dayAgo, MathContext.DECIMAL64).doubleValue() * 100;
        return new PortfolioValuation(List.copyOf(rows), total, change, changePercent, unpriced);
    }
}
