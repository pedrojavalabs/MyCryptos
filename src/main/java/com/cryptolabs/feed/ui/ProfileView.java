package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.portfolio.PortfolioService;
import com.cryptolabs.feed.user.User;
import com.cryptolabs.feed.user.UserService;
import com.cryptolabs.feed.user.UserService.AccountException;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The signed-in user's account: details, and forms to change email and password. */
@Route("profile")
@PageTitle("Profile · My Cryptos")
@PermitAll
public class ProfileView extends Div {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private final UserService users;
    private final String username;

    private final Span emailValue = new Span();

    public ProfileView(UserService users, PortfolioService portfolio, AuthenticationContext auth) {
        this.users = users;
        // @PermitAll guarantees a signed-in user
        this.username = auth.getPrincipalName().orElseThrow();
        User user = users.profile(username);
        addClassName("profile-page");

        Button back = new Button("Live feed", VaadinIcon.ARROW_LEFT.create(),
                e -> getUI().ifPresent(ui -> ui.navigate(DashboardView.class)));
        back.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        Button signOut = new Button("Sign out", VaadinIcon.SIGN_OUT.create(), e -> auth.logout());
        signOut.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        Div top = new Div(back, new H1("My Cryptos"), signOut);
        top.addClassName("profile-top");

        int assets = portfolio.holdings(username).size();
        add(top, summary(user, assets), details(user), emailForm(), passwordForm());
    }

    private Component summary(User user, int assets) {
        Span avatar = new Span(user.getUsername().substring(0, 1).toUpperCase(Locale.ROOT));
        avatar.addClassName("profile-avatar");
        Span name = new Span(user.getUsername());
        name.addClassName("profile-name");
        Span role = new Span(user.getRole().name().toLowerCase(Locale.ROOT));
        role.addClassName("profile-role");
        Span since = new Span("Member since " + DATE.format(user.getCreatedAt())
                + " · " + assets + (assets == 1 ? " asset" : " assets") + " in portfolio");
        since.addClassName("profile-since");

        Div text = new Div(new Div(name, role), since);
        Div card = new Div(avatar, text);
        card.addClassNames("profile-card", "profile-summary");
        return card;
    }

    private Component details(User user) {
        emailValue.setText(user.getEmail());
        Div card = section("Account details",
                row("Username", new Span(user.getUsername())),
                row("Email", emailValue),
                row("Role", new Span(user.getRole().name().charAt(0) + user.getRole().name().substring(1).toLowerCase(Locale.ROOT))),
                row("Created", new Span(DATE.format(user.getCreatedAt()))));
        Span note = new Span("Your username can't be changed.");
        note.addClassName("profile-note");
        card.add(note);
        return card;
    }

    private Component emailForm() {
        EmailField email = new EmailField("New email");
        email.setRequired(true);
        email.setWidthFull();
        PasswordField password = new PasswordField("Current password");
        password.setRequired(true);
        password.setWidthFull();
        Span error = errorLabel();

        Button save = new Button("Update email", e -> {
            error.setText("");
            try {
                User updated = users.changeEmail(username, password.getValue(), email.getValue());
                emailValue.setText(updated.getEmail());
                email.clear();
                password.clear();
                success("Email updated");
            } catch (AccountException ex) {
                error.setText(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        return section("Change email", email, password, error, save);
    }

    private Component passwordForm() {
        PasswordField current = new PasswordField("Current password");
        current.setRequired(true);
        current.setWidthFull();
        PasswordField next = new PasswordField("New password");
        next.setRequired(true);
        next.setHelperText("At least 8 characters");
        next.setWidthFull();
        PasswordField confirm = new PasswordField("Confirm new password");
        confirm.setRequired(true);
        confirm.setWidthFull();
        Span error = errorLabel();

        Button save = new Button("Update password", e -> {
            error.setText("");
            if (!next.getValue().equals(confirm.getValue())) {
                error.setText("New passwords do not match");
                return;
            }
            try {
                users.changePassword(username, current.getValue(), next.getValue());
                current.clear();
                next.clear();
                confirm.clear();
                success("Password updated. Use it the next time you sign in.");
            } catch (AccountException ex) {
                error.setText(ex.getMessage());
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        return section("Change password", current, next, confirm, error, save);
    }

    private static Div section(String title, Component... content) {
        Div card = new Div(new H2(title));
        card.add(content);
        card.addClassName("profile-card");
        return card;
    }

    private static Div row(String label, Component value) {
        Span l = new Span(label);
        l.addClassName("profile-label");
        Div row = new Div(l, value);
        row.addClassName("profile-row");
        return row;
    }

    private static Span errorLabel() {
        Span error = new Span();
        error.addClassName("auth-error");
        return error;
    }

    private static void success(String message) {
        Notification.show(message, 4000, Notification.Position.TOP_CENTER)
                .addThemeVariants(NotificationVariant.LUMO_SUCCESS);
    }
}
