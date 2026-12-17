package com.routealert.ui.views;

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
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import java.util.Locale;

/**
 * Community contributor registration view with server-side validation and BCrypt password hashing.
 */
@Route(value = "register", layout = MainLayout.class)
public class RegisterView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private final I18nService i18n;

    private final H1 title = new H1();
    private final Paragraph sub = new Paragraph();
    private final TextField fullNameField = new TextField();
    private final EmailField emailField = new EmailField();
    private final TextField phoneField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final PasswordField confirmField = new PasswordField();
    private final Button registerBtn = new Button("", VaadinIcon.USER.create());
    private final Span alreadySpan = new Span();
    private final RouterLink loginLink = new RouterLink("", LoginView.class);

    public RegisterView(AuthService authService, I18nService i18n) {
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div card = new Div();
        card.addClassName("ra-auth-card");

        title.getStyle().set("margin", "0 0 0.4rem 0").set("font-size", "1.6rem").set("color", "var(--ra-text-dark)");
        sub.getStyle().set("margin", "0 0 1.25rem 0").set("color", "var(--ra-text-muted)").set("font-size", "0.92rem");

        fullNameField.setWidthFull();
        fullNameField.setRequiredIndicatorVisible(true);

        emailField.setWidthFull();
        emailField.setRequiredIndicatorVisible(true);

        phoneField.setWidthFull();
        phoneField.setPlaceholder("+91-98000-00000");

        passwordField.setWidthFull();
        passwordField.setRequiredIndicatorVisible(true);

        confirmField.setWidthFull();
        confirmField.setRequiredIndicatorVisible(true);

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
                UiAlerts.showSuccess(i18n.get("register.success"));
                UI.getCurrent().navigate(LoginView.class);
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });

        Div loginPrompt = new Div();
        loginPrompt.getStyle().set("margin-top", "1.1rem").set("text-align", "center")
                .set("font-size", "0.9rem").set("color", "var(--ra-text-body)");
        loginPrompt.add(alreadySpan, new Span(" "), loginLink);

        card.add(title, sub, fullNameField, emailField, phoneField, passwordField, confirmField, registerBtn, loginPrompt);

        Div wrapper = new Div(card);
        wrapper.addClassName("ra-container");
        add(wrapper, MainLayout.buildFooter());

        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("register.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        applyLocalizedTexts(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "register.pageTitle"));
        }
        title.setText(i18n.get(locale, "register.title"));
        sub.setText(i18n.get(locale, "register.subtitle"));
        fullNameField.setLabel(i18n.get(locale, "register.fullName"));
        emailField.setLabel(i18n.get(locale, "register.email"));
        phoneField.setLabel(i18n.get(locale, "register.phone"));
        passwordField.setLabel(i18n.get(locale, "register.password"));
        confirmField.setLabel(i18n.get(locale, "register.confirmPassword"));
        registerBtn.setText(i18n.get(locale, "register.button"));
        alreadySpan.setText(i18n.get(locale, "register.already"));
        loginLink.setText(i18n.get(locale, "register.signInLink"));
    }
}
