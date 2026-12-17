package com.routealert.ui.views;

import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.OptionalParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Serves informational footer pages: About, Contact, Privacy Policy, and Help.
 */
@Route(value = "info", layout = MainLayout.class)
@PageTitle("Information – RouteAlert")
public class InfoPageView extends VerticalLayout implements HasUrlParameter<String> {

    private final Div container = new Div();

    public InfoPageView() {
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        container.addClassName("ra-container");
        add(container, MainLayout.buildFooter());
    }

    @Override
    public void setParameter(BeforeEvent event, @OptionalParameter String section) {
        container.removeAll();
        String key = section != null ? section.toLowerCase() : "about";

        Div card = new Div();
        card.addClassName("ra-card");

        switch (key) {
            case "contact" -> card.add(
                    new H1("Contact RouteAlert"),
                    new Paragraph("Have feedback, partnership inquiries, or urgent road data corrections?"),
                    new H3("Support Channels"),
                    new Paragraph("Operations Desk: support@routealert.org"),
                    new Paragraph("Moderation Team: admin@routealert.org"),
                    new Paragraph("Community Hub: Bengaluru Urban Mobility Initiative")
            );
            case "privacy" -> card.add(
                    new H1("Privacy Policy"),
                    new Paragraph("RouteAlert collects only the minimum account information required to authenticate "
                            + "community contributors and prevent spam or duplicate disruption reports."),
                    new H3("Data Protection"),
                    new Paragraph("Passwords are stored exclusively as salted BCrypt hashes. Public visitors can browse "
                            + "approved road disruptions on the Live Map without creating an account or sharing personal data.")
            );
            case "help" -> card.add(
                    new H1("Help & Reporting Guide"),
                    new H3("How do I report a road disruption?"),
                    new Paragraph("Sign in or create a free contributor account, open 'Report Disruption', pin the "
                            + "location on the map or enter latitude/longitude, provide affected road details and timings, and submit."),
                    new H3("Why isn't my report visible immediately?"),
                    new Paragraph("Every submission starts in PENDING status until an administrator verifies it to protect "
                            + "commuters from inaccurate or duplicate alerts."),
                    new H3("Note on Traffic Data"),
                    new Paragraph("RouteAlert displays community-submitted and admin-verified disruptions and manual detour "
                            + "guidance. It does not claim live automated GPS traffic flow telemetry.")
            );
            default -> card.add(
                    new H1("About RouteAlert"),
                    new Paragraph("One person's report can save hundreds of people from an unexpected road disruption."),
                    new Paragraph("RouteAlert is a community-driven road disruption and public event awareness platform built "
                            + "with Java 21, Vaadin, Spring Boot, MySQL (JDBC), and OpenStreetMap via Leaflet.js."),
                    new H3("Why RouteAlert Exists"),
                    new Paragraph("Traditional navigation tools frequently lag behind sudden local closures caused by "
                            + "festivals, processions, rallies, utility repairs, and civic gatherings. RouteAlert bridges "
                            + "that gap with verified local reporting and practical alternative route guidance.")
            );
        }

        container.add(card);
    }
}
