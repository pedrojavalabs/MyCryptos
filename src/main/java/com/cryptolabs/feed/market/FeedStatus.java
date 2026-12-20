package com.cryptolabs.feed.market;

public enum FeedStatus {
    CONNECTING("Connecting", "contrast"),
    LIVE("Live", "success"),
    STALE("Stale", "error"),
    RECONNECTING("Reconnecting", "contrast"),
    DISCONNECTED("Disconnected", "error"),
    SIMULATED("Simulated", "warning");

    private final String label;
    private final String badgeTheme;

    FeedStatus(String label, String badgeTheme) {
        this.label = label;
        this.badgeTheme = badgeTheme;
    }

    public String label() {
        return label;
    }

    /** Lumo badge variant used in the UI. */
    public String badgeTheme() {
        return badgeTheme;
    }
}
