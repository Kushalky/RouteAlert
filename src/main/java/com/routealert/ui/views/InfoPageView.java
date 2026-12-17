package com.routealert.ui.views;

import com.routealert.service.I18nService;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.OptionalParameter;
import com.vaadin.flow.router.Route;

import java.util.Locale;

/**
 * Serves informational footer pages: About, Contact, Privacy Policy, and Help.
 */
@Route(value = "info", layout = MainLayout.class)
public class InfoPageView extends VerticalLayout implements HasUrlParameter<String>, LocaleChangeObserver, HasDynamicTitle {

    private final I18nService i18n;
    private final Div container = new Div();
    private String currentSection = "about";

    public InfoPageView(I18nService i18n) {
        this.i18n = i18n;
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        container.addClassName("ra-container");
        add(container, MainLayout.buildFooter());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("info.pageTitle");
    }

    @Override
    public void setParameter(BeforeEvent event, @OptionalParameter String section) {
        this.currentSection = section != null ? section.toLowerCase() : "about";
        renderSection(i18n.getCurrentLocale());
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        renderSection(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void renderSection(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "info.pageTitle"));
        }

        container.removeAll();
        Div card = new Div();
        card.addClassName("ra-card");

        switch (currentSection) {
            case "contact" -> card.add(
                    new H1(i18n.get(locale, "info.contact.title")),
                    new Paragraph(i18n.get(locale, "info.contact.p1")),
                    new H3(i18n.get(locale, "info.contact.h3")),
                    new Paragraph(i18n.get(locale, "info.contact.p2")),
                    new Paragraph(i18n.get(locale, "info.contact.p3")),
                    new Paragraph(i18n.get(locale, "info.contact.p4"))
            );
            case "privacy" -> card.add(
                    new H1(i18n.get(locale, "info.privacy.title")),
                    new Paragraph(i18n.get(locale, "info.privacy.p1")),
                    new H3(i18n.get(locale, "info.privacy.h3")),
                    new Paragraph(i18n.get(locale, "info.privacy.p2"))
            );
            case "help" -> card.add(
                    new H1(i18n.get(locale, "info.help.title")),
                    new H3(i18n.get(locale, "info.help.q1")),
                    new Paragraph(i18n.get(locale, "info.help.a1")),
                    new H3(i18n.get(locale, "info.help.q2")),
                    new Paragraph(i18n.get(locale, "info.help.a2")),
                    new H3(i18n.get(locale, "info.help.q3")),
                    new Paragraph(i18n.get(locale, "info.help.a3"))
            );
            default -> card.add(
                    new H1(i18n.get(locale, "info.about.title")),
                    new Paragraph(i18n.get(locale, "info.about.p1")),
                    new Paragraph(i18n.get(locale, "info.about.p2")),
                    new H3(i18n.get(locale, "info.about.h3")),
                    new Paragraph(i18n.get(locale, "info.about.p3"))
            );
        }

        container.add(card);
    }
}
