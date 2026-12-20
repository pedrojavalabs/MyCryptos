package com.cryptolabs.feed.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Display formatting for prices, percentages and volumes. */
public final class PriceFormat {

    private PriceFormat() {
    }

    /** Scales decimals to the magnitude: 97,012.55 · 3.4512 · 0.00001834. */
    public static String price(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        double abs = value.abs().doubleValue();
        int decimals = abs >= 100 ? 2 : abs >= 1 ? 4 : abs >= 0.01 ? 5 : 8;
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(decimals);
        nf.setMaximumFractionDigits(decimals);
        return nf.format(value);
    }

    /** Account value in the quote currency: 12,345.67 */
    public static String money(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return nf.format(value);
    }

    /** Signed money amount: +1,234.50 · -87.10 */
    public static String signedMoney(BigDecimal value) {
        return value == null ? "—" : (value.signum() > 0 ? "+" : "") + money(value);
    }

    /** Amount of a coin, without trailing zeros: 0.25 · 1,500 · 0.00012345 */
    public static String quantity(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(18);
        return nf.format(value.stripTrailingZeros());
    }

    public static String percent(double value) {
        return String.format(Locale.US, "%+.2f%%", value);
    }

    /** 1.23B · 456.7M · 12.3K */
    public static String compact(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        double v = value.doubleValue();
        double abs = Math.abs(v);
        if (abs >= 1e12) {
            return String.format(Locale.US, "%.2fT", v / 1e12);
        }
        if (abs >= 1e9) {
            return String.format(Locale.US, "%.2fB", v / 1e9);
        }
        if (abs >= 1e6) {
            return String.format(Locale.US, "%.1fM", v / 1e6);
        }
        if (abs >= 1e3) {
            return String.format(Locale.US, "%.1fK", v / 1e3);
        }
        return String.format(Locale.US, "%.2f", v);
    }

    public static String changeClass(double change) {
        return change > 0 ? "up" : change < 0 ? "down" : "flat";
    }
}
