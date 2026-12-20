package com.cryptolabs.feed;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.theme.Theme;
import com.vaadin.flow.theme.lumo.Lumo;

/**
 * Application shell: enables server push (so ticks reach the browser without polling)
 * and applies the dark trading theme.
 */
@Push
@Theme(value = "cryptofeed", variant = Lumo.DARK)
public class AppShell implements AppShellConfigurator {
}
