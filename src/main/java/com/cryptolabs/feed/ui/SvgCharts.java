package com.cryptolabs.feed.ui;

import java.util.Locale;

/** Lightweight SVG charts generated server-side from numeric history (no chart license needed). */
public final class SvgCharts {

    private SvgCharts() {
    }

    /** Polyline points for a sparkline, e.g. {@code "0.0,12.3 1.5,11.9 ..."}. */
    public static String sparklinePoints(double[] values, double width, double height, double pad) {
        if (values.length < 2) {
            return "";
        }
        double[] range = minMax(values);
        double span = range[1] - range[0];
        StringBuilder sb = new StringBuilder(values.length * 12);
        for (int i = 0; i < values.length; i++) {
            double x = i * width / (values.length - 1);
            double y = span == 0 ? height / 2 : pad + (height - 2 * pad) * (1 - (values[i] - range[0]) / span);
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(String.format(Locale.ROOT, "%.1f,%.1f", x, y));
        }
        return sb.toString();
    }

    /** Area chart with min/max guides, used in the detail panel. */
    public static String areaChart(double[] values, int width, int height, String color) {
        if (values.length < 2) {
            return "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 %d %d' class='detail-chart'>"
                    .formatted(width, height)
                    + "<text x='50%' y='50%' text-anchor='middle' class='chart-empty'>Collecting data…</text></svg>";
        }
        double pad = 14;
        String points = sparklinePoints(values, width, height, pad);
        String first = points.substring(0, points.indexOf(','));
        String area = "M" + points.replace(" ", " L") + " L" + width + "," + height + " L" + first + "," + height + " Z";
        String line = "M" + points.replace(" ", " L");

        return String.format(Locale.ROOT, """
                <svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 %1$d %2$d' preserveAspectRatio='none' class='detail-chart'>
                  <defs>
                    <linearGradient id='fill' x1='0' y1='0' x2='0' y2='1'>
                      <stop offset='0%%' stop-color='%3$s' stop-opacity='0.35'/>
                      <stop offset='100%%' stop-color='%3$s' stop-opacity='0'/>
                    </linearGradient>
                  </defs>
                  <line x1='0' x2='%1$d' y1='%4$.1f' y2='%4$.1f' class='guide'/>
                  <line x1='0' x2='%1$d' y1='%5$.1f' y2='%5$.1f' class='guide'/>
                  <path d='%6$s' fill='url(#fill)'/>
                  <path d='%7$s' fill='none' stroke='%3$s' stroke-width='2' vector-effect='non-scaling-stroke'/>
                </svg>
                """, width, height, color, pad, height - pad, area, line);
    }

    private static double[] minMax(double[] values) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double v : values) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        return new double[] {min, max};
    }
}
