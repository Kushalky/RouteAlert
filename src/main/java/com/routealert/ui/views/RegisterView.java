package com.routealert.ui.views;

import com.routealert.security.AuthService;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

/**
 * Community contributor registration view with server-side validation and BCrypt password hashing.
 */
@Route(value = "register", layout = MainLayout.class)
@PageTitle("Join Community – RouteAlert")
public class RegisterView extends VerticalLayout {

    public RegisterView(AuthService authService) {
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div card = new Div();
        card.addClassName("ra-auth-card");

        H1 title = new H1("Create Your Account");
        title.getStyle().set("margin", "0 0 0.4rem 0").set("font-size", "1.6rem").set("color", "#0f172a");
        Paragraph sub = new Paragraph("Become a community contributor and help keep local roads transparent.");
        sub.getStyle().set("margin", "0 0 1.25rem 0").set("color", "#64748b").set("font-size", "0.92rem");

        TextField fullNameField = new TextField("Full Name");
        fullNameField.setWidthFull();
        fullNameField.setRequiredIndicatorVisible(true);

        EmailField emailField = new EmailField("Email Address");
        emailField.setWidthFull();
        emailField.setRequiredIndicatorVisible(true);

        TextField phoneField = new TextField("Phone Number (Optional)");
        phoneField.setWidthFull();
        phoneField.setPlaceholder("+91-98000-00000");

        PasswordField passwordField = new PasswordField("Password (min 8 characters)");
        passwordField.setWidthFull();
        passwordField.setRequiredIndicatorVisible(true);

        PasswordField confirmField = new PasswordField("Confirm Password");
        confirmField.setWidthFull();
        confirmField.setRequiredIndicatorVisible(true);

        Button registerBtn = new Button("Create Account", VaadinIcon.USER.create());
        registerBtn.addClassName("ra-btn-accent");
        registerBtn.setWidthFull();
        registerBtn.getStyle().set("margin-top", "1rem").set("padding", "0.65rem");

        registerBtn.addClickListener(e -> {
            try {
                authService.register(
                        fullNameField.getValue(),
                        emailField.getValue(),
                        passwordField.getValue(),
                        confirmField.getValue(),
                        phoneField.getValue()
                );
                UiAlerts.showSuccess("Registration successful! Please sign in with your new account.");
                UI.getCurrent().navigate(LoginView.class);
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });

        Div loginPrompt = new Div();
        loginPrompt.getStyle().set("margin-top", "1.1rem").set("text-align", "center").set("font-size", "0.9rem");
        loginPrompt.add(new Span("Already registered? "), new RouterLink("Sign in here", LoginView.class));

        card.add(title, sub, fullNameField, emailField, phoneField, passwordField, confirmField, registerBtn, loginPrompt);

        Div wrapper = new Div(card);
        wrapper.addClassName("ra-container");
        add(wrapper, MainLayout.buildFooter());
    }
}
