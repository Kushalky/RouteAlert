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
import com.routealert.service.FeedbackService;
import com.routealert.service.FeedbackService.SubmissionOutcome;
import com.routealert.service.I18nService;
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
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Full details page for an event, including Community Verification (+10 pts)
 * and Disruption Status Feedback (Still Active / Road Reopened / Information Incorrect, +15 pts).
 */
@Route(value = "event", layout = MainLayout.class)
public class EventDetailsView extends VerticalLayout implements HasUrlParameter<Long>, LocaleChangeObserver, HasDynamicTitle {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final EventService eventService;
    private final ConfirmationService confirmationService;
    private final FeedbackService feedbackService;
    private final SessionManager sessionManager;
    private final I18nService i18n;
    private final Div container = new Div();
    private Long currentEventId;

    public EventDetailsView(EventService eventService,
                            ConfirmationService confirmationService,
                            FeedbackService feedbackService,
                            SessionManager sessionManager,
                            I18nService i18n) {
        this.eventService = eventService;
        this.confirmationService = confirmationService;
        this.feedbackService = feedbackService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();
        container.addClassName("ra-container");
        add(container, MainLayout.buildFooter());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("details.pageTitle");
    }

    @Override
    public void setParameter(BeforeEvent beforeEvent, Long eventId) {
        this.currentEventId = eventId;
        renderEvent(eventId, i18n.getCurrentLocale());
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        if (currentEventId != null) {
            renderEvent(currentEventId, i18n.localeForCode(event.getLocale().getLanguage()));
        }
    }

    private void renderEvent(Long eventId, Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "details.pageTitle"));
        }

        container.removeAll();
        Optional<Event> eventOpt = eventService.getEventDetails(eventId);
        if (eventOpt.isEmpty()) {
            Div notFound = new Div();
            notFound.addClassName("ra-card");
            notFound.getStyle().set("text-align", "center");
            notFound.add(
                    new H3(i18n.get(locale, "details.notFoundTitle")),
                    new Paragraph(i18n.get(locale, "details.notFoundBody")),
                    new Button(i18n.get(locale, "details.backToMap"), e -> UI.getCurrent().navigate(LiveMapView.class))
            );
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
                    new H3(i18n.get(locale, "details.pendingTitle")),
                    new Paragraph(i18n.get(locale, "details.pendingBody")),
                    new Button(i18n.get(locale, "details.exploreBtn"), e -> UI.getCurrent().navigate(ExploreEventsView.class))
            );
            container.add(restricted);
            return;
        }

        Button backBtn = new Button(i18n.get(locale, "details.backToMap"), VaadinIcon.ARROW_LEFT.create(),
                e -> UI.getCurrent().navigate(LiveMapView.class));
        backBtn.addClassName("ra-btn-secondary");
        backBtn.getStyle().set("margin-bottom", "1rem");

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
                .set("color", "var(--ra-text-body)").set("max-width", "760px").set("margin", "0.65rem auto 1rem auto");

        String gmapsPinUrl = String.format("https://www.google.com/maps/search/?api=1&query=%f,%f",
                ev.getLatitude(), ev.getLongitude());
        String gmapsDirectionsUrl = String.format("https://www.google.com/maps/dir/?api=1&destination=%f,%f",
                ev.getLatitude(), ev.getLongitude());

        Anchor viewInGoogleMaps = new Anchor(gmapsPinUrl, "");
        viewInGoogleMaps.setTarget("_blank");
        viewInGoogleMaps.getElement().setAttribute("rel", "noopener");
        Button gmapsPinBtn = new Button(i18n.get(locale, "details.openInGmaps"), VaadinIcon.EXTERNAL_LINK.create());
        gmapsPinBtn.addClassName("ra-btn-gmaps");
        viewInGoogleMaps.add(gmapsPinBtn);

        Anchor routeInGoogleMaps = new Anchor(gmapsDirectionsUrl, "");
        routeInGoogleMaps.setTarget("_blank");
        routeInGoogleMaps.getElement().setAttribute("rel", "noopener");
        Button gmapsDirBtn = new Button(i18n.get(locale, "details.detourInGmaps"), VaadinIcon.LOCATION_ARROW.create());
        gmapsDirBtn.addClassName("ra-btn-primary");
        routeInGoogleMaps.add(gmapsDirBtn);

        HorizontalLayout gmapsBar = new HorizontalLayout(viewInGoogleMaps, routeInGoogleMaps);
        gmapsBar.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        gmapsBar.getStyle().set("flex-wrap", "wrap").set("gap", "0.75rem");

        headerCard.add(badgeRow, title, desc, gmapsBar);

        Div grid = new Div();
        grid.addClassName("ra-grid-2");
        grid.getStyle().set("margin-bottom", "1.25rem");

        Div detailsCard = new Div();
        detailsCard.addClassName("ra-card");
        detailsCard.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.75rem");

        RoadClosure rc = ev.getRoadClosure();
        detailsCard.add(
                detailHeading(i18n.get(locale, "details.infoHeading")),
                infoRow(i18n.get(locale, "common.location"), ev.getLocationName()),
                infoRow(i18n.get(locale, "common.affectedRoad"), rc != null ? rc.getRoadName() : i18n.get(locale, "common.unspecifiedRoad")),
                infoRow(i18n.get(locale, "details.label.startTime"), ev.getStartTime().format(FMT)),
                infoRow(i18n.get(locale, "details.label.endTime"), ev.getEndTime().format(FMT)),
                infoRow(i18n.get(locale, "details.label.reportedBy"), ev.getReportedByName() != null ? ev.getReportedByName() : i18n.get(locale, "common.communityMember")),
                infoRow(i18n.get(locale, "details.label.lastUpdated"), ev.getUpdatedAt() != null ? ev.getUpdatedAt().format(FMT) : i18n.get(locale, "common.recently")),
                infoRow(i18n.get(locale, "details.label.coordinates"), String.format("%.5f, %.5f", ev.getLatitude(), ev.getLongitude()))
        );

        if (ev.getPrimaryImagePath() != null && !ev.getPrimaryImagePath().isBlank()) {
            Image photo = new Image(ev.getPrimaryImagePath(), ev.getTitle());
            photo.addClassName("ra-event-image");
            detailsCard.add(photo);
        }

        Div mapCard = new Div();
        mapCard.addClassName("ra-card");
        mapCard.add(detailHeading(i18n.get(locale, "details.mapHeading")));
        LeafletMapComponent map = new LeafletMapComponent(ev.getLatitude(), ev.getLongitude(), 15, false);
        map.getStyle().set("height", "360px").set("min-height", "320px");
        map.setMarkers(List.of(ev), false);
        mapCard.add(map);

        grid.add(detailsCard, mapCard);

        Div altRouteCard = buildAlternativeRouteSection(ev, locale);
        Div communityCard = buildCommunityVerificationCard(ev, currentUser.orElse(null), locale);
        Div statusFeedbackCard = buildDisruptionFeedbackCard(ev, currentUser.orElse(null), locale);

        container.add(backBtn, headerCard, grid, altRouteCard, communityCard, statusFeedbackCard);
    }

    private Div buildAlternativeRouteSection(Event ev, Locale locale) {
        Div panel = new Div();
        panel.addClassName("ra-alt-route-panel");
        panel.getStyle().set("margin-bottom", "1.25rem").set("text-align", "center");

        H3 heading = new H3(i18n.get(locale, "details.alt.heading"));
        heading.getStyle().set("margin", "0 0 0.65rem 0").set("color", "var(--ra-text-dark)");
        panel.add(heading);

        Optional<AlternativeRouteSuggestion> suggestionOpt = eventService.getAlternativeRoute(ev);
        if (suggestionOpt.isEmpty()) {
            panel.add(new Paragraph(i18n.get(locale, "details.alt.none", ev.getAffectedLocation())));
            return panel;
        }

        AlternativeRouteSuggestion sug = suggestionOpt.get();
        panel.add(
                infoRow(i18n.get(locale, "details.alt.originalRoad"), sug.getOriginalRoad()),
                infoRow(i18n.get(locale, "details.alt.suggestedRoad"),
                        sug.getSuggestedAlternativeRoad() != null ? sug.getSuggestedAlternativeRoad() : i18n.get(locale, "details.alt.seeInstructions")),
                infoRow(i18n.get(locale, "details.alt.routeDesc"),
                        sug.getDescription() != null ? sug.getDescription() : i18n.get(locale, "details.alt.followSignage")),
                infoRow(i18n.get(locale, "details.alt.extra"), sug.getAdditionalInstructions())
        );
        return panel;
    }

    private Div buildCommunityVerificationCard(Event ev, User user, Locale locale) {
        Div card = new Div();
        card.addClassName("ra-card");
        card.getStyle().set("text-align", "center").set("margin-bottom", "1.25rem");

        H3 heading = new H3(i18n.get(locale, "details.verify.heading"));
        heading.getStyle().set("margin", "0 0 0.45rem 0").set("color", "var(--ra-text-dark)");

        Span statsText = new Span(i18n.get(locale, "details.verify.stats", ev.getConfirmationCount(), ev.getFlagCount()));
        statsText.getStyle().set("display", "block").set("margin-bottom", "1rem")
                .set("font-weight", "600").set("color", "var(--ra-primary)");

        card.add(heading, statsText);

        if (ev.getStatus() != ReportStatus.APPROVED) {
            card.add(new Span(i18n.get(locale, "details.verify.closed", i18n.translateReportStatus(ev.getStatus()))));
            return card;
        }

        if (user == null) {
            Paragraph prompt = new Paragraph(i18n.get(locale, "details.verify.signInPrompt"));
            prompt.getStyle().set("color", "var(--ra-text-muted)").set("font-size", "0.9rem");
            Button loginToVote = new Button(i18n.get(locale, "details.verify.signInBtn"), VaadinIcon.SIGN_IN.create(),
                    e -> UI.getCurrent().navigate(LoginView.class));
            loginToVote.addClassName("ra-btn-primary");
            card.add(prompt, loginToVote);
            return card;
        }

        Optional<ConfirmationStatus> existingVote = confirmationService.getUserFeedbackStatus(user.getUserId(), ev.getEventId());
        if (existingVote.isPresent()) {
            Span alreadyVoted = new Span(existingVote.get().getDisplayName());
            alreadyVoted.addClassNames("ra-badge", "status-approved");
            card.add(alreadyVoted);
            return card;
        }

        Button confirmBtn = new Button(i18n.get(locale, "details.verify.confirmBtn"), VaadinIcon.THUMBS_UP.create());
        confirmBtn.addClassName("ra-btn-primary");
        confirmBtn.addClickListener(e -> submitCommunityVote(user, ev.getEventId(), ConfirmationStatus.CONFIRMED));

        Button flagBtn = new Button(i18n.get(locale, "details.verify.flagBtn"), VaadinIcon.FLAG.create());
        flagBtn.addClassName("ra-btn-accent");
        flagBtn.addClickListener(e -> submitCommunityVote(user, ev.getEventId(), ConfirmationStatus.FLAGGED));

        HorizontalLayout btnRow = new HorizontalLayout(confirmBtn, flagBtn);
        btnRow.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        btnRow.getStyle().set("flex-wrap", "wrap").set("gap", "0.75rem");
        card.add(btnRow);
        return card;
    }

    private Div buildDisruptionFeedbackCard(Event ev, User user, Locale locale) {
        Div card = new Div();
        card.addClassName("ra-card");
        card.getStyle().set("text-align", "center");

        H3 heading = new H3(i18n.get(locale, "details.statusFeedback.heading"));
        heading.getStyle().set("margin", "0 0 0.35rem 0").set("color", "var(--ra-text-dark)");
        Paragraph sub = new Paragraph(i18n.get(locale, "details.statusFeedback.subtitle"));
        sub.getStyle().set("margin", "0 0 0.9rem 0").set("color", "var(--ra-text-muted)").set("font-size", "0.88rem");
        card.add(heading, sub);

        if (feedbackService.hasSubmittedDisruptionFeedback(ev.getEventId())) {
            Span done = new Span(i18n.get(locale, "details.statusFeedback.submitted"));
            done.addClassNames("ra-badge", "status-approved");
            card.add(done);
            return card;
        }

        Button activeBtn = new Button(i18n.get(locale, "details.statusFeedback.stillActive"), VaadinIcon.CHECK_CIRCLE.create());
        activeBtn.addClassName("ra-btn-secondary");

        Button reopenedBtn = new Button(i18n.get(locale, "details.statusFeedback.reopened"), VaadinIcon.ROAD.create());
        reopenedBtn.addClassName("ra-btn-secondary");

        Button incorrectBtn = new Button(i18n.get(locale, "details.statusFeedback.incorrect"), VaadinIcon.WARNING.create());
        incorrectBtn.addClassName("ra-btn-secondary");

        activeBtn.addClickListener(e -> handleDisruptionFeedback(user, ev.getEventId(), "Still Active", locale));
        reopenedBtn.addClickListener(e -> handleDisruptionFeedback(user, ev.getEventId(), "Road Reopened", locale));
        incorrectBtn.addClickListener(e -> handleDisruptionFeedback(user, ev.getEventId(), "Information Incorrect", locale));

        HorizontalLayout row = new HorizontalLayout(activeBtn, reopenedBtn, incorrectBtn);
        row.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        row.getStyle().set("flex-wrap", "wrap").set("gap", "0.65rem");
        card.add(row);
        return card;
    }

    private void handleDisruptionFeedback(User user, Long eventId, String choice, Locale locale) {
        try {
            SubmissionOutcome outcome = feedbackService.submitDisruptionFeedback(user, eventId, choice);
            if (outcome.pointsAwarded() > 0) {
                UiAlerts.showSuccess(i18n.get(locale, "details.statusFeedback.toastPoints", outcome.pointsAwarded()));
            } else {
                UiAlerts.showSuccess(i18n.get(locale, "details.statusFeedback.toast"));
            }
            renderEvent(eventId, locale);
        } catch (Exception ex) {
            UiAlerts.showError(ex.getMessage());
        }
    }

    private void submitCommunityVote(User user, Long eventId, ConfirmationStatus status) {
        Locale locale = i18n.getCurrentLocale();
        try {
            confirmationService.submitFeedback(user, eventId, status);
            UiAlerts.showSuccess(i18n.get(locale,
                    status == ConfirmationStatus.CONFIRMED ? "details.verify.confirmedToast" : "details.verify.flaggedToast"));
            renderEvent(eventId, locale);
        } catch (Exception ex) {
            UiAlerts.showError(ex.getMessage());
        }
    }

    private H3 detailHeading(String text) {
        H3 h = new H3(text);
        h.getStyle().set("margin", "0 0 0.5rem 0").set("font-size", "1.1rem")
                .set("color", "var(--ra-text-dark)").set("text-align", "center");
        return h;
    }

    private Div infoRow(String label, String value) {
        Div row = new Div();
        row.getStyle().set("margin-bottom", "0.35rem").set("font-size", "0.93rem");
        Span l = new Span(label + ": ");
        l.getStyle().set("font-weight", "700").set("color", "var(--ra-text-dark)");
        Span v = new Span(value != null && !value.isBlank() ? value : "N/A");
        v.getStyle().set("color", "var(--ra-text-body)");
        row.add(l, v);
        return row;
    }
}
