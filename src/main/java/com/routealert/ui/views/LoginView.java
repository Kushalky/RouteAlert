package com.routealert.ui.views;

import com.routealert.model.User;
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
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

/**
 * Session-based login view authenticating registered contributors and administrators.
 */
@Route(value = "login", layout = MainLayout.class)
@PageTitle("Sign In – RouteAlert")
public class LoginView extends VerticalLayout {

    public LoginView(AuthService authService) {
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div card = new Div();
        card.addClassName("ra-auth-card");

        H1 title = new H1("Sign In to RouteAlert");
        title.getStyle().set("margin", "0 0 0.4rem 0").set("font-size", "1.6rem").set("color", "#0f172a");
        Paragraph sub = new Paragraph("Submit road disruption alerts and confirm active community reports.");
        sub.getStyle().set("margin", "0 0 1.35rem 0").set("color", "#64748b").set("font-size", "0.92rem");

        EmailField emailField = new EmailField("Email Address");
        emailField.setWidthFull();
        emailField.setRequiredIndicatorVisible(true);

        PasswordField passwordField = new PasswordField("Password");
        passwordField.setWidthFull();
        passwordField.setRequiredIndicatorVisible(true);

        Button loginBtn = new Button("Sign In", VaadinIcon.SIGN_IN.create());
        loginBtn.addClassName("ra-btn-primary");
        loginBtn.setWidthFull();
        loginBtn.getStyle().set("margin-top", "1rem").set("padding", "0.65rem");

        loginBtn.addClickListener(e -> {
            try {
                User user = authService.login(emailField.getValue(), passwordField.getValue());
                UiAlerts.showSuccess("Welcome back, " + user.getFullName() + "!");
                if (user.canModerateReports()) {
                    UI.getCurrent().getPage().setLocation("/admin");
                } else {
                    UI.getCurrent().getPage().setLocation("/my-contributions");
                }
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });

        Div demoHint = new Div();
        demoHint.getStyle()
                .set("margin-top", "1.25rem")
                .set("padding", "0.85rem")
                .set("border-radius", "10px")
                .set("background", "#eff6ff")
                .set("border", "1px solid #bfdbfe")
                .set("font-size", "0.82rem")
                .set("color", "#1e3a8a");
        demoHint.add(
                new Span("Demo Accounts (after running routealert.sql):"),
                new Div(new Span("Admin: admin@routealert.org / Admin@123")),
                new Div(new Span("Contributor: aarav@routealert.org / User@123"))
        );

        Div registerPrompt = new Div();
        registerPrompt.getStyle().set("margin-top", "1.1rem").set("text-align", "center").set("font-size", "0.9rem");
        registerPrompt.add(new Span("New to RouteAlert? "), new RouterLink("Create an account", RegisterView.class));

        card.add(title, sub, emailField, passwordField, loginBtn, demoHint, registerPrompt);

        Div wrapper = new Div(card);
        wrapper.addClassName("ra-container");
        add(wrapper, MainLayout.buildFooter());
    }
}
