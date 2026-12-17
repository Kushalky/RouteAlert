package com.routealert.ui.views;

import com.routealert.model.User;
import com.routealert.security.AuthService;
import com.routealert.service.I18nService;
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
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import java.util.Locale;

/**
 * Session-based login view authenticating registered contributors and administrators.
 */
@Route(value = "login", layout = MainLayout.class)
public class LoginView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private final I18nService i18n;

    private final H1 title = new H1();
    private final Paragraph sub = new Paragraph();
    private final EmailField emailField = new EmailField();
    private final PasswordField passwordField = new PasswordField();
    private final Button loginBtn = new Button("", VaadinIcon.SIGN_IN.create());
    private final Span demoHeader = new Span();
    private final Span newUserSpan = new Span();
    private final RouterLink registerLink = new RouterLink("", RegisterView.class);

    public LoginView(AuthService authService, I18nService i18n) {
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div card = new Div();
        card.addClassName("ra-auth-card");

        title.getStyle().set("margin", "0 0 0.4rem 0").set("font-size", "1.6rem").set("color", "var(--ra-text-dark)");
        sub.getStyle().set("margin", "0 0 1.35rem 0").set("color", "var(--ra-text-muted)").set("font-size", "0.92rem");

        emailField.setWidthFull();
        emailField.setRequiredIndicatorVisible(true);

        passwordField.setWidthFull();
        passwordField.setRequiredIndicatorVisible(true);

        loginBtn.addClassName("ra-btn-primary");
        loginBtn.setWidthFull();
        loginBtn.getStyle().set("margin-top", "1rem").set("padding", "0.65rem");

        loginBtn.addClickListener(e -> {
            try {
                User user = authService.login(emailField.getValue(), passwordField.getValue());
                UiAlerts.showSuccess(i18n.get("login.welcome", user.getFullName()));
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
        demoHint.addClassName("ra-info-box");
        demoHint.add(
                demoHeader,
                new Div(new Span("Admin: admin@routealert.org / Admin@123")),
                new Div(new Span("Contributor: aarav@routealert.org / User@123"))
        );

        Div registerPrompt = new Div();
        registerPrompt.getStyle().set("margin-top", "1.1rem").set("text-align", "center")
                .set("font-size", "0.9rem").set("color", "var(--ra-text-body)");
        registerPrompt.add(newUserSpan, new Span(" "), registerLink);

        card.add(title, sub, emailField, passwordField, loginBtn, demoHint, registerPrompt);

        Div wrapper = new Div(card);
        wrapper.addClassName("ra-container");
        add(wrapper, MainLayout.buildFooter());

        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("login.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        applyLocalizedTexts(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "login.pageTitle"));
        }
        title.setText(i18n.get(locale, "login.title"));
        sub.setText(i18n.get(locale, "login.subtitle"));
        emailField.setLabel(i18n.get(locale, "login.email"));
        passwordField.setLabel(i18n.get(locale, "login.password"));
        loginBtn.setText(i18n.get(locale, "login.button"));
        demoHeader.setText(i18n.get(locale, "login.demoHeader"));
        newUserSpan.setText(i18n.get(locale, "login.newUser"));
        registerLink.setText(i18n.get(locale, "login.createLink"));
    }
}
