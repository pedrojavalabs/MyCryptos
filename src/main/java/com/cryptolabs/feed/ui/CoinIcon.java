package com.cryptolabs.feed.ui;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lit template for a coin icon in a grid cell. Icons are bundled under
 * META-INF/resources/coins/ as &lt;base&gt;.png or &lt;base&gt;.webp. The layout is set inline as well as in styles.css, so
 * the icon is sized and centred even before the theme loads. The letter badge is hidden until
 * the image fails to load. Grids reuse row elements while scrolling, so onload/onerror swap them
 * back and forth on every src change.
 *
 * <p>The template reads the renderer properties {@code icon} (the image path, from
 * {@link #src(String)}) and {@code initial} (first letter of the base).
 */
final class CoinIcon {

    /** Icon size in px; keep in sync with .coin in styles.css. */
    static final int SIZE_PX = 22;

    private static final String[] EXTENSIONS = {".png", ".webp"};
    private static final Map<String, String> SOURCES = new ConcurrentHashMap<>();

    private CoinIcon() {
    }

    /** Path of the bundled icon for a base asset, e.g. {@code coins/btc.png}. */
    static String src(String base) {
        return SOURCES.computeIfAbsent(base.toLowerCase(Locale.ROOT), name -> {
            ClassLoader loader = CoinIcon.class.getClassLoader();
            for (String ext : EXTENSIONS) {
                if (loader.getResource("META-INF/resources/coins/" + name + ext) != null) {
                    return "coins/" + name + ext;
                }
            }
            return "coins/" + name + ".png"; // missing: the image fails and the letter badge shows
        });
    }

    static String template() {
        String px = SIZE_PX + "px";
        return "<span class='coin' style='display:inline-flex;align-items:center;justify-content:center;"
                + "flex:0 0 " + px + ";width:" + px + ";height:" + px + ";margin-right:var(--lumo-space-s,8px)'>"
                + "<img src='${item.icon}' alt='' width='" + SIZE_PX + "' height='" + SIZE_PX + "'"
                + " style='display:block;width:" + px + ";height:" + px + ";border-radius:50%;object-fit:contain'"
                + " onerror=\"this.style.display='none';this.nextElementSibling.style.display='flex'\""
                + " onload=\"this.style.display='block';this.nextElementSibling.style.display='none'\">"
                + "<span class='coin-fallback' style='display:none;width:" + px + ";height:" + px + "'>"
                + "${item.initial}</span></span>";
    }
}
