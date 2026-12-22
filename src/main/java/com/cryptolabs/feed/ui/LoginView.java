package com.cryptolabs.feed.ui;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;

@Route("login")
@PageTitle("Sign in · My Cryptos")
@AnonymousAllowed
public class LoginView extends Div implements BeforeEnterObserver {

    private final LoginForm form = new LoginForm();
    private final AuthenticationContext auth;

    public LoginView(AuthenticationContext auth) {
        this.auth = auth;
        addClassName("auth-page");

        LoginI18n i18n = LoginI18n.createDefault();
        i18n.getForm().setTitle("Sign in");
        i18n.getErrorMessage().setTitle("Wrong username or password");
        i18n.getErrorMessage().setMessage("Check your details and try again.");
        // The form's second button (normally "Forgot password") is used as Register; styles.css
        // places it beside "Log in".
        i18n.getForm().setForgotPassword("Register");
        form.setI18n(i18n);
        form.setAction("login"); // handled by Spring Security
        form.setForgotPasswordButtonVisible(true);
        form.addForgotPasswordListener(e -> getUI().ifPresent(ui -> ui.navigate(RegisterView.class)));
        form.addClassName("login-form");

        Anchor back = new Anchor("", "Back to the live feed");
        Div links = new Div(back);
        links.addClassName("auth-links");
        Div card = new Div(new H1("My Cryptos"), form, links);
        card.addClassName("auth-card");
        add(card);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (auth.isAuthenticated()) {
            event.forwardTo(DashboardView.class); // already signed in: go to the feed
            return;
        }
        form.setError(event.getLocation().getQueryParameters().getParameters().containsKey("error"));
    }
}
