package com.cryptolabs.feed.ui;

import com.cryptolabs.feed.user.UserService;
import com.cryptolabs.feed.user.UserService.RegistrationException;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route("register")
@PageTitle("Create account · My Cryptos")
@AnonymousAllowed
public class RegisterView extends Div {

    private final TextField username = new TextField("Username");
    private final EmailField email = new EmailField("Email");
    private final PasswordField password = new PasswordField("Password");
    private final PasswordField confirm = new PasswordField("Confirm password");
    private final Span error = new Span();

    public RegisterView(UserService userService) {
        addClassName("auth-page");

        username.setRequired(true);
        username.setAutofocus(true);
        email.setRequired(true);
        password.setRequired(true);
        password.setHelperText("At least 8 characters");
        confirm.setRequired(true);
        error.addClassName("auth-error");

        Button create = new Button("Create account", e -> submit(userService));
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        create.addClickShortcut(Key.ENTER);

        Div form = new Div(new H2("Create account"), username, email, password, confirm, error, create);
        form.addClassName("auth-form");

        Div card = new Div(new H1("My Cryptos"), form, new Anchor("login", "Already have an account? Sign in"));
        card.addClassName("auth-card");
        add(card);
    }

    private void submit(UserService userService) {
        error.setText("");
        if (!password.getValue().equals(confirm.getValue())) {
            error.setText("Passwords do not match");
            return;
        }
        try {
            userService.register(username.getValue(), email.getValue(), password.getValue());
        } catch (RegistrationException ex) {
            error.setText(ex.getMessage());
            return;
        }
        Notification.show("Account created. You can sign in now.", 4000, Notification.Position.TOP_CENTER)
                .addThemeVariants(NotificationVariant.LUMO_SUCCESS);
        getUI().ifPresent(ui -> ui.navigate(LoginView.class));
    }
}
