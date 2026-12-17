package com.routealert.ui.views;

import com.routealert.enums.ConfirmationStatus;
import com.routealert.enums.ReportStatus;
import com.routealert.model.AlternativeRouteSuggestion;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.ConfirmationService;
import com.routealert.service.EventService;
import com.routealert.ui.components.LeafletMapComponent;
import com.routealert.ui.components.StatusBadge;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Full details page for an event, displaying affected roads, timings, Leaflet map pin,
 * Google Maps collaboration buttons, uploaded photo, alternative route instructions,
 * and community confirmation/flag buttons.
 */
@Route(value = "event", layout = MainLayout.class)
@PageTitle("Event Details – RouteAlert")
public class EventDetailsView extends VerticalLayout implements HasUrlParameter<Long> {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final EventService eventService;
    private final ConfirmationService confirmationService;
    private final SessionManager sessionManager;
    private final Div container = new Div();

    public EventDetailsView(EventService eventService,
                            ConfirmationService confirmationService,
                            SessionManager sessionManager) {
        this.eventService = eventService;
        this.confirmationService = confirmationService;
        this.sessionManager = sessionManager;

        setPadding(false);
        setSpacing(false);
        setWidthFull();
        container.addClassName("ra-container");
        add(container, MainLayout.buildFooter());
    }

    @Override
    public void setParameter(BeforeEvent beforeEvent, Long eventId) {
        renderEvent(eventId);
    }

    private void renderEvent(Long eventId) {
        container.removeAll();
        Optional<Event> eventOpt = eventService.getEventDetails(eventId);
        if (eventOpt.isEmpty()) {
            Div notFound = new Div();
            notFound.addClassName("ra-card");
            notFound.getStyle().set("text-align", "center");
            notFound.add(new H3("Event Not Found"),
                    new Paragraph("The requested event could not be located."),
                    new Button("Back to Live Map", e -> UI.getCurrent().navigate(LiveMapView.class)));
            container.add(notFound);
            return;
        }

        Event ev = eventOpt.get();
        Optional<User> currentUser = sessionManager.getCurrentUser();
        boolean isAdmin = currentUser.map(User::canModerateReports).orElse(false);

        if (!ev.getStatus().isPubliclyListable() && !isAdmin) {
            Div restricted = new Div();
            restricted.addClassName("ra-card");
            restricted.getStyle().set("text-align", "center");
            restricted.add(
                    new H3("Pending Verification"),
                    new Paragraph("This disruption report is currently awaiting administrator verification or is no longer public."),
                    new Button("Explore Verified Events", e -> UI.getCurrent().navigate(ExploreEventsView.class))
            );
            container.add(restricted);
            return;
        }

        Button backBtn = new Button("Back to Live Map", VaadinIcon.ARROW_LEFT.create(),
                e -> UI.getCurrent().navigate(LiveMapView.class));
        backBtn.getStyle().set("margin-bottom", "1rem");

        // Centered Header Card
        Div headerCard = new Div();
        headerCard.addClassName("ra-card");
        headerCard.getStyle().set("margin-bottom", "1.25rem").set("text-align", "center");

        HorizontalLayout badgeRow = new HorizontalLayout();
        badgeRow.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        badgeRow.getStyle().set("flex-wrap", "wrap").set("gap", "0.5rem").set("margin-bottom", "0.75rem");
        badgeRow.add(
                StatusBadge.forCategory(ev.getCategory()),
                StatusBadge.forEventLifecycle(ev.getLifecycleLabel(), ev.getStatus())
        );
        if (ev.getRoadClosure() != null) {
            badgeRow.add(StatusBadge.forDisruptionLevel(ev.getRoadClosure().getDisruptionLevel()));
        }

        H1 title = new H1(ev.getTitle());
        title.addClassName("ra-page-title");

        Paragraph desc = new Paragraph(ev.getDescription());
        desc.getStyle().set("font-size", "1.02rem").set("line-height", "1.65")
                .set("color", "#334155").set("max-width", "760px").set("margin", "0.65rem auto 1rem auto");

        // Google Maps Collaboration Buttons
        String gmapsPinUrl = String.format("https://www.google.com/maps/search/?api=1&query=%f,%f",
                ev.getLatitude(), ev.getLongitude());
        String gmapsDirectionsUrl = String.format("https://www.google.com/maps/dir/?api=1&destination=%f,%f",
                ev.getLatitude(), ev.getLongitude());

        Anchor viewInGoogleMaps = new Anchor(gmapsPinUrl, "");
        viewInGoogleMaps.setTarget("_blank");
        viewInGoogleMaps.getElement().setAttribute("rel", "noopener");
        Button gmapsPinBtn = new Button("Open Location in Google Maps", VaadinIcon.EXTERNAL_LINK.create());
        gmapsPinBtn.addClassName("ra-btn-gmaps");
        viewInGoogleMaps.add(gmapsPinBtn);

        Anchor routeInGoogleMaps = new Anchor(gmapsDirectionsUrl, "");
        routeInGoogleMaps.setTarget("_blank");
        routeInGoogleMaps.getElement().setAttribute("rel", "noopener");
        Button gmapsDirBtn = new Button("Detour via Google Maps Directions", VaadinIcon.LOCATION_ARROW.create());
        gmapsDirBtn.addClassName("ra-btn-primary");
        routeInGoogleMaps.add(gmapsDirBtn);

        HorizontalLayout gmapsBar = new HorizontalLayout(viewInGoogleMaps, routeInGoogleMaps);
        gmapsBar.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        gmapsBar.getStyle().set("flex-wrap", "wrap").set("gap", "0.75rem");

        headerCard.add(badgeRow, title, desc, gmapsBar);

        // Two-Column Body: Details + Map
        Div grid = new Div();
        grid.addClassName("ra-grid-2");
        grid.getStyle().set("margin-bottom", "1.25rem");

        Div detailsCard = new Div();
        detailsCard.addClassName("ra-card");
        detailsCard.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.75rem");

        RoadClosure rc = ev.getRoadClosure();
        detailsCard.add(
                detailHeading("Disruption Information"),
                infoRow("Location", ev.getLocationName()),
                infoRow("Affected Road", rc != null ? rc.getRoadName() : "Not specified"),
                infoRow("Start Time", ev.getStartTime().format(FMT)),
                infoRow("End Time", ev.getEndTime().format(FMT)),
                infoRow("Reported By", ev.getReportedByName() != null ? ev.getReportedByName() : "Community Member"),
                infoRow("Last Updated", ev.getUpdatedAt() != null ? ev.getUpdatedAt().format(FMT) : "Recently"),
                infoRow("Coordinates", String.format("%.5f, %.5f", ev.getLatitude(), ev.getLongitude()))
        );

        if (ev.getPrimaryImagePath() != null && !ev.getPrimaryImagePath().isBlank()) {
            Image photo = new Image(ev.getPrimaryImagePath(), ev.getTitle());
            photo.addClassName("ra-event-image");
            detailsCard.add(photo);
        }

        Div mapCard = new Div();
        mapCard.addClassName("ra-card");
        mapCard.add(detailHeading("Exact Location on Map"));
        LeafletMapComponent map = new LeafletMapComponent(ev.getLatitude(), ev.getLongitude(), 15, false);
        map.getStyle().set("height", "360px").set("min-height", "320px");
        map.setMarkers(List.of(ev), false);
        mapCard.add(map);

        grid.add(detailsCard, mapCard);

        // Alternative Route Panel
        Div altRouteCard = buildAlternativeRouteSection(ev);

        // Community Confirmation Section
        Div communityCard = buildCommunityVerificationCard(ev, currentUser.orElse(null));

        container.add(backBtn, headerCard, grid, altRouteCard, communityCard);
    }

    private Div buildAlternativeRouteSection(Event ev) {
        Div panel = new Div();
        panel.addClassName("ra-alt-route-panel");
        panel.getStyle().set("margin-bottom", "1.25rem").set("text-align", "center");

        H3 heading = new H3("Alternative Route Guidance");
        heading.getStyle().set("margin", "0 0 0.65rem 0").set("color", "#0f172a");
        panel.add(heading);

        Optional<AlternativeRouteSuggestion> suggestionOpt = eventService.getAlternativeRoute(ev);
        if (suggestionOpt.isEmpty()) {
            panel.add(new Paragraph("No specific alternative route has been added yet. Please exercise caution near "
                    + ev.getAffectedLocation() + "."));
            return panel;
        }

        AlternativeRouteSuggestion sug = suggestionOpt.get();
        panel.add(
                infoRow("Original Affected Road", sug.getOriginalRoad()),
                infoRow("Suggested Alternative Road", sug.getSuggestedAlternativeRoad() != null ? sug.getSuggestedAlternativeRoad() : "See instructions"),
                infoRow("Route Description", sug.getDescription() != null ? sug.getDescription() : "Follow local signage"),
                infoRow("Additional Instructions", sug.getAdditionalInstructions())
        );
        return panel;
    }

    private Div buildCommunityVerificationCard(Event ev, User user) {
        Div card = new Div();
        card.addClassName("ra-card");
        card.getStyle().set("text-align", "center");

        H3 heading = new H3("Community Verification");
        heading.getStyle().set("margin", "0 0 0.45rem 0").set("color", "#0f172a");

        Span statsText = new Span(String.format(
                "%d community confirmation(s)  •  %d inaccuracy flag(s)",
                ev.getConfirmationCount(), ev.getFlagCount()
        ));
        statsText.getStyle().set("display", "block").set("margin-bottom", "1rem")
                .set("font-weight", "600").set("color", "#2563eb");

        card.add(heading, statsText);

        if (ev.getStatus() != ReportStatus.APPROVED) {
            card.add(new Span("Community voting is closed because this event is " + ev.getStatus().getDisplayName() + "."));
            return card;
        }

        if (user == null) {
            Button loginToVote = new Button("Sign in to Confirm or Flag This Report", VaadinIcon.SIGN_IN.create(),
                    e -> UI.getCurrent().navigate(LoginView.class));
            loginToVote.addClassName("ra-btn-primary");
            card.add(loginToVote);
            return card;
        }

        Optional<ConfirmationStatus> existingVote = confirmationService.getUserFeedbackStatus(user.getUserId(), ev.getEventId());
        if (existingVote.isPresent()) {
            Span alreadyVoted = new Span("You already marked this event as: " + existingVote.get().getDisplayName());
            alreadyVoted.addClassNames("ra-badge", "status-approved");
            card.add(alreadyVoted);
            return card;
        }

        Button confirmBtn = new Button("Confirm This Report", VaadinIcon.THUMBS_UP.create());
        confirmBtn.addClassName("ra-btn-primary");
        confirmBtn.addClickListener(e -> submitCommunityVote(user, ev.getEventId(), ConfirmationStatus.CONFIRMED));

        Button flagBtn = new Button("Report Incorrect Information", VaadinIcon.FLAG.create());
        flagBtn.addClassName("ra-btn-accent");
        flagBtn.addClickListener(e -> submitCommunityVote(user, ev.getEventId(), ConfirmationStatus.FLAGGED));

        HorizontalLayout btnRow = new HorizontalLayout(confirmBtn, flagBtn);
        btnRow.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        btnRow.getStyle().set("flex-wrap", "wrap").set("gap", "0.75rem");
        card.add(btnRow);
        return card;
    }

    private void submitCommunityVote(User user, Long eventId, ConfirmationStatus status) {
        try {
            confirmationService.submitFeedback(user, eventId, status);
            UiAlerts.showSuccess("Thank you! Your feedback (" + status.getDisplayName() + ") has been recorded.");
            renderEvent(eventId);
        } catch (Exception ex) {
            UiAlerts.showError(ex.getMessage());
        }
    }

    private H3 detailHeading(String text) {
        H3 h = new H3(text);
        h.getStyle().set("margin", "0 0 0.5rem 0").set("font-size", "1.1rem")
                .set("color", "#0f172a").set("text-align", "center");
        return h;
    }

    private Div infoRow(String label, String value) {
        Div row = new Div();
        row.getStyle().set("margin-bottom", "0.35rem").set("font-size", "0.93rem");
        Span l = new Span(label + ": ");
        l.getStyle().set("font-weight", "700").set("color", "#0f172a");
        Span v = new Span(value != null && !value.isBlank() ? value : "N/A");
        v.getStyle().set("color", "#334155");
        row.add(l, v);
        return row;
    }
}
