package com.cryptolabs.feed.ui;

/**
 * Lit template for a coin icon in a grid cell. Icons are bundled under
 * META-INF/resources/coins/&lt;base&gt;.png. The layout is set inline as well as in styles.css, so
 * the icon is sized and centred even before the theme loads. The letter badge is hidden until
 * the image fails to load. Grids reuse row elements while scrolling, so onload/onerror swap them
 * back and forth on every src change.
 *
 * <p>The template reads the renderer properties {@code icon} (lower-case base, e.g. "btc") and
 * {@code initial} (first letter of the base).
 */
final class CoinIcon {

    /** Icon size in px; keep in sync with .coin in styles.css. */
    static final int SIZE_PX = 22;

    private CoinIcon() {
    }

    static String template() {
        String px = SIZE_PX + "px";
        return "<span class='coin' style='display:inline-flex;align-items:center;justify-content:center;"
                + "flex:0 0 " + px + ";width:" + px + ";height:" + px + ";margin-right:var(--lumo-space-s,8px)'>"
                + "<img src='coins/${item.icon}.png' alt='' width='" + SIZE_PX + "' height='" + SIZE_PX + "'"
                + " style='display:block;width:" + px + ";height:" + px + ";border-radius:50%;object-fit:contain'"
                + " onerror=\"this.style.display='none';this.nextElementSibling.style.display='flex'\""
                + " onload=\"this.style.display='block';this.nextElementSibling.style.display='none'\">"
                + "<span class='coin-fallback' style='display:none;width:" + px + ";height:" + px + "'>"
                + "${item.initial}</span></span>";
    }
}
