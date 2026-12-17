package com.routealert.ui.views;

import com.routealert.model.Event;
import com.routealert.model.RouteSearchResult;
import com.routealert.model.RouteSearchResult.MatchedDisruption;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.EventService;
import com.routealert.service.FeedbackService;
import com.routealert.service.FeedbackService.SubmissionOutcome;
import com.routealert.service.I18nService;
import com.routealert.service.RouteSearchService;
import com.routealert.ui.components.LeafletMapComponent;
import com.routealert.ui.components.StatusBadge;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Primary Home Page featuring:
 * 1. Enhanced Hero Section ("Every Journey Deserves a Clear Road.")
 * 2. Source/Destination Route Search & Interactive Map (with Route Feedback + Alternative Route)
 * 3. Three compact sections: How RouteAlert Works, Recent Road Disruptions, Community Contribution.
 */
@Route(value = "", layout = MainLayout.class)
public class HomeView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final RouteSearchService routeSearchService;
    private final EventService eventService;
    private final FeedbackService feedbackService;
    private final SessionManager sessionManager;
    private final I18nService i18n;

    // Enhanced Hero Section UI
    private final Span heroBadge = new Span();
    private final Span heroHeadingPrefix = new Span();
    private final Span heroHeadingAccent = new Span();
    private final Paragraph heroHighlightSub = new Paragraph();
    private final Paragraph heroDescription = new Paragraph();
    private final Button heroCheckRouteBtn = new Button("", VaadinIcon.SEARCH.create());
    private final Button heroExploreBtn = new Button("", VaadinIcon.ROAD.create());

    // Route search section UI
    private final H2 searchSectionTitle = new H2();
    private final Paragraph searchSectionSubtitle = new Paragraph();
    private final Span sourceMicroLabel = new Span();
    private final Span destMicroLabel = new Span();
    private final ComboBox<String> sourceInput = new ComboBox<>();
    private final ComboBox<String> destinationInput = new ComboBox<>();
    private final Button swapBtn = new Button("", VaadinIcon.EXCHANGE.create());
    private final Button searchRouteBtn = new Button();
    private final Span quickTestLabel = new Span();

    // Results & Map section UI
    private final H2 resultsHeading = new H2();
    private final LeafletMapComponent routeMap = new LeafletMapComponent(12.9716, 77.5946, 12, false);
    private final Paragraph mapCaption = new Paragraph();
    private final Div resultBannerSlot = new Div();
    private final Div disruptionCardsSlot = new Div();

    // Section A: How RouteAlert Works
    private final H2 howTitle = new H2();
    private final Paragraph howSubtitle = new Paragraph();
    private final H3 step1Title = new H3();
    private final Paragraph step1Desc = new Paragraph();
    private final H3 step2Title = new H3();
    private final Paragraph step2Desc = new Paragraph();
    private final H3 step3Title = new H3();
    private final Paragraph step3Desc = new Paragraph();

    // Section B: Recent Road Disruptions
    private final H2 recentTitle = new H2();
    private final Paragraph recentSubtitle = new Paragraph();
    private final RouterLink viewAllLink = new RouterLink("", ExploreEventsView.class);
    private final Div recentGrid = new Div();
    private List<Event> cachedRecentEvents = List.of();
    private boolean recentLoadFailed = false;

    // Section C: Community Contribution
    private final H2 ctaTitle = new H2();
    private final Paragraph ctaSubtitle = new Paragraph();
    private final Button ctaReportBtn = new Button("", VaadinIcon.PLUS_CIRCLE.create());

    private RouteSearchResult lastSearchResult;

    public HomeView(RouteSearchService routeSearchService,
                    EventService eventService,
                    FeedbackService feedbackService,
                    SessionManager sessionManager,
                    I18nService i18n) {
        this.routeSearchService = routeSearchService;
        this.eventService = eventService;
        this.feedbackService = feedbackService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div pageWrap = new Div();
        pageWrap.addClassName("ra-page-wrap");

        pageWrap.add(
                buildHeroSection(),
                buildRouteSearchSection(),
                buildRouteResultsContainer(),
                buildHowItWorksSection(),
                buildRecentDisruptionsSection(),
                buildCommunityCtaSection(),
                MainLayout.buildFooter()
        );

        add(pageWrap);
        applyLocalizedTexts(i18n.getCurrentLocale());
        loadInitialPublicMap();
        loadRecentActiveDisruptions();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        Optional<SessionManager.PendingAiMapPayload> pending = sessionManager.consumePendingAiRoute();
        if (pending.isPresent()) {
            RouteSearchResult aiRoute = pending.get().routeResult();
            if (aiRoute != null && aiRoute.getSourceLabel() != null && aiRoute.getDestinationLabel() != null) {
                sourceInput.setValue(aiRoute.getSourceLabel());
                destinationInput.setValue(aiRoute.getDestinationLabel());
                lastSearchResult = aiRoute;
                renderRouteSearchOutcome(aiRoute, i18n.getCurrentLocale(), true);
                attachEvent.getUI().getPage().executeJs(
                        "document.getElementById('route-results-anchor')?.scrollIntoView({behavior:'smooth', block:'start'});"
                );
            }
        }
    }

    @Override
    public String getPageTitle() {
        return i18n.get("home.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        Locale loc = i18n.localeForCode(event.getLocale().getLanguage());
        applyLocalizedTexts(loc);
        renderRecentDisruptionsCards(loc);
        if (lastSearchResult != null) {
            renderRouteSearchOutcome(lastSearchResult, loc, false);
        }
    }

    private Div buildHeroSection() {
        Div hero = new Div();
        hero.addClassName("ra-hero-banner");

        heroBadge.addClassName("ra-hero-pill");

        H1 mainHeading = new H1();
        mainHeading.addClassName("ra-hero-heading");
        heroHeadingAccent.addClassName("ra-hero-accent");
        mainHeading.add(heroHeadingPrefix, new Span(" "), heroHeadingAccent);

        heroHighlightSub.addClassName("ra-hero-subtitle");
        heroDescription.addClassName("ra-hero-description");

        heroCheckRouteBtn.addClassName("ra-btn-primary");
        heroCheckRouteBtn.getStyle().set("padding", "0.68rem 1.35rem");
        heroCheckRouteBtn.addClickListener(e -> UI.getCurrent().getPage().executeJs(
                "document.getElementById('route-search-anchor')?.scrollIntoView({behavior:'smooth', block:'start'});"
        ));

        heroExploreBtn.addClassName("ra-btn-secondary");
        heroExploreBtn.getStyle().set("padding", "0.68rem 1.35rem");
        heroExploreBtn.addClickListener(e -> UI.getCurrent().navigate(ExploreEventsView.class));

        HorizontalLayout heroActions = new HorizontalLayout(heroCheckRouteBtn, heroExploreBtn);
        heroActions.setPadding(false);
        heroActions.setSpacing(false);
        heroActions.getStyle().set("gap", "0.75rem").set("flex-wrap", "wrap").set("margin-top", "1rem");

        hero.add(heroBadge, mainHeading, heroHighlightSub, heroDescription, heroActions);
        return hero;
    }

    private Div buildRouteSearchSection() {
        Div section = new Div();
        section.setId("route-search-anchor");
        section.addClassName("ra-home-search-section");

        searchSectionTitle.addClassName("ra-section-title");
        searchSectionTitle.getStyle().set("font-size", "1.4rem");
        searchSectionSubtitle.addClassName("ra-section-subtitle");

        List<String> suggestedLocations = routeSearchService.getSuggestedLocations();

        Div sourceCard = buildInputCard(sourceMicroLabel, sourceInput, suggestedLocations, "#16A34A", null);

        swapBtn.addClassName("ra-inline-swap-btn");
        swapBtn.addClickListener(e -> {
            String srcVal = sourceInput.getValue();
            String dstVal = destinationInput.getValue();
            sourceInput.setValue(dstVal);
            destinationInput.setValue(srcVal);
        });

        Div destinationCard = buildInputCard(destMicroLabel, destinationInput, suggestedLocations, "#EF4444", swapBtn);

        searchRouteBtn.addClassNames("ra-btn-primary", "ra-search-route-btn");
        searchRouteBtn.setWidthFull();
        searchRouteBtn.addClickListener(e -> performRouteSearch());

        HorizontalLayout quickRoutes = new HorizontalLayout();
        quickRoutes.addClassName("ra-quick-routes");
        quickRoutes.setAlignItems(FlexComponent.Alignment.CENTER);
        quickRoutes.getStyle().set("flex-wrap", "wrap").set("gap", "0.45rem").set("margin-top", "0.75rem");

        quickTestLabel.getStyle().set("font-size", "0.8rem").set("color", "var(--ra-text-muted)").set("font-weight", "600");

        quickRoutes.add(
                quickTestLabel,
                quickRouteChip("Majestic → Hebbal", "Majestic (Kempegowda Bus Station), Bengaluru", "Hebbal Flyover, Bengaluru"),
                quickRouteChip("MG Road → Silk Board", "MG Road & Brigade Road Junction, Bengaluru", "Silk Board Junction, Bengaluru"),
                quickRouteChip("Electronic City → Whitefield", "Electronic City, Bengaluru", "Whitefield, Bengaluru")
        );

        section.add(searchSectionTitle, searchSectionSubtitle, sourceCard, destinationCard, searchRouteBtn, quickRoutes);
        return section;
    }

    private Div buildInputCard(Span microLabel,
                               ComboBox<String> comboBox,
                               List<String> suggestions,
                               String iconColor,
                               Button rightHeaderButton) {
        Div box = new Div();
        box.addClassName("ra-route-input-card");

        HorizontalLayout labelRow = new HorizontalLayout();
        labelRow.setWidthFull();
        labelRow.setPadding(false);
        labelRow.setSpacing(false);
        labelRow.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        labelRow.setAlignItems(FlexComponent.Alignment.CENTER);

        microLabel.addClassName("ra-input-micro-label");
        labelRow.add(microLabel);
        if (rightHeaderButton != null) {
            labelRow.add(rightHeaderButton);
        }

        comboBox.setItems(suggestions);
        comboBox.setAllowCustomValue(true);
        comboBox.addCustomValueSetListener(ev -> comboBox.setValue(ev.getDetail()));
        comboBox.setClearButtonVisible(true);
        comboBox.setWidthFull();
        comboBox.addClassName("ra-clean-combobox");

        Icon pin = VaadinIcon.MAP_MARKER.create();
        pin.setSize("20px");
        pin.getStyle().set("color", iconColor);
        comboBox.setPrefixComponent(pin);

        box.add(labelRow, comboBox);
        return box;
    }

    private Button quickRouteChip(String label, String src, String dst) {
        Button chip = new Button(label);
        chip.addClassName("ra-chip-btn");
        chip.addClickListener(e -> {
            sourceInput.setValue(src);
            destinationInput.setValue(dst);
            performRouteSearch();
        });
        return chip;
    }

    private Div buildRouteResultsContainer() {
        Div container = new Div();
        container.setId("route-results-anchor");
        container.addClassName("ra-results-container");

        HorizontalLayout headingRow = new HorizontalLayout();
        headingRow.setPadding(false);
        headingRow.setSpacing(false);
        headingRow.setAlignItems(FlexComponent.Alignment.CENTER);
        headingRow.getStyle().set("gap", "0.5rem").set("margin-bottom", "0.85rem");

        Icon mapIcon = VaadinIcon.GLOBE.create();
        mapIcon.setSize("18px");
        mapIcon.getStyle().set("color", "var(--ra-text-dark)");

        resultsHeading.addClassName("ra-results-heading");
        headingRow.add(mapIcon, resultsHeading);

        routeMap.addClassName("ra-home-map");
        mapCaption.addClassName("ra-map-caption");
        disruptionCardsSlot.addClassName("ra-grid-2");

        container.add(headingRow, routeMap, mapCaption, resultBannerSlot, disruptionCardsSlot);
        return container;
    }

    private Div buildHowItWorksSection() {
        Div section = new Div();
        section.addClassName("ra-home-section");

        Div header = new Div();
        header.getStyle().set("margin-bottom", "12px");
        howTitle.addClassName("ra-subsection-title");
        howSubtitle.addClassName("ra-subsection-subtitle");
        header.add(howTitle, howSubtitle);

        Div cards = new Div();
        cards.addClassName("ra-grid-3");
        cards.add(
                buildHowCard(VaadinIcon.SEARCH, step1Title, step1Desc),
                buildHowCard(VaadinIcon.BELL, step2Title, step2Desc),
                buildHowCard(VaadinIcon.GROUP, step3Title, step3Desc)
        );

        section.add(header, cards);
        return section;
    }

    private Div buildHowCard(VaadinIcon iconType, H3 title, Paragraph desc) {
        Div card = new Div();
        card.addClassName("ra-how-card");

        Span iconBadge = new Span(iconType.create());
        iconBadge.addClassName("ra-how-icon-badge");

        card.add(iconBadge, title, desc);
        return card;
    }

    private Div buildRecentDisruptionsSection() {
        Div section = new Div();
        section.addClassName("ra-home-section");

        Div headerRow = new Div();
        headerRow.addClassName("ra-section-header-row");

        Div left = new Div();
        recentTitle.addClassName("ra-subsection-title");
        recentSubtitle.addClassName("ra-subsection-subtitle");
        left.add(recentTitle, recentSubtitle);

        viewAllLink.addClassName("ra-view-all-link");

        headerRow.add(left, viewAllLink);
        recentGrid.addClassName("ra-recent-grid");

        section.add(headerRow, recentGrid);
        return section;
    }

    private Div buildCommunityCtaSection() {
        Div section = new Div();
        section.addClassName("ra-home-section");

        Div ctaCard = new Div();
        ctaCard.addClassName("ra-cta-card");

        Div copy = new Div();
        copy.add(ctaTitle, ctaSubtitle);

        ctaReportBtn.addClassName("ra-btn-primary");
        ctaReportBtn.getStyle().set("padding", "0.7rem 1.35rem").set("white-space", "nowrap");
        ctaReportBtn.addClickListener(e -> {
            if (sessionManager.isLoggedIn()) {
                UI.getCurrent().navigate(ReportEventView.class);
            } else {
                UiAlerts.showInfo(i18n.get("auth.loginRequiredToReport"));
                UI.getCurrent().navigate(LoginView.class);
            }
        });

        ctaCard.add(copy, ctaReportBtn);
        section.add(ctaCard);
        return section;
    }

    private void loadRecentActiveDisruptions() {
        recentLoadFailed = false;
        try {
            List<Event> active = eventService.searchPublicEvents(null, null, "ACTIVE", null, false);
            cachedRecentEvents = active.stream().limit(4).toList();
        } catch (Exception ex) {
            cachedRecentEvents = List.of();
            recentLoadFailed = true;
        }
        renderRecentDisruptionsCards(i18n.getCurrentLocale());
    }

    private void renderRecentDisruptionsCards(Locale locale) {
        recentGrid.removeAll();
        if (recentLoadFailed) {
            Div err = new Div();
            err.addClassName("ra-card");
            err.setText(i18n.get(locale, "home.recent.error"));
            recentGrid.add(err);
            return;
        }
        if (cachedRecentEvents.isEmpty()) {
            Div empty = new Div();
            empty.addClassName("ra-card");
            empty.setText(i18n.get(locale, "home.recent.empty"));
            recentGrid.add(empty);
            return;
        }

        for (Event ev : cachedRecentEvents) {
            recentGrid.add(buildCompactRecentCard(ev, locale));
        }
    }

    private Div buildCompactRecentCard(Event ev, Locale locale) {
        Div card = new Div();
        card.addClassName("ra-recent-card");
        card.addClickListener(e -> UI.getCurrent().navigate(EventDetailsView.class, ev.getEventId()));

        HorizontalLayout badges = new HorizontalLayout();
        badges.setPadding(false);
        badges.setSpacing(false);
        badges.getStyle().set("flex-wrap", "wrap").set("gap", "0.35rem");
        badges.add(
                StatusBadge.forCategory(ev.getCategory()),
                StatusBadge.forEventLifecycle(ev.getLifecycleLabel(), ev.getStatus())
        );

        H3 title = new H3(ev.getTitle());
        title.addClassName("ra-recent-card-title");

        String roadName = ev.getRoadClosure() != null && ev.getRoadClosure().getRoadName() != null
                ? ev.getRoadClosure().getRoadName()
                : i18n.get(locale, "common.unspecifiedRoad");

        Div meta = new Div();
        meta.addClassName("ra-recent-meta");
        meta.add(
                compactMetaRow(VaadinIcon.MAP_MARKER, i18n.get(locale, "home.recent.location"), ev.getLocationName()),
                compactMetaRow(VaadinIcon.ROAD, i18n.get(locale, "home.recent.affectedRoad"), roadName)
        );

        card.add(badges, title, meta);
        return card;
    }

    private Div compactMetaRow(VaadinIcon iconType, String label, String value) {
        Div row = new Div();
        row.getStyle().set("display", "flex").set("align-items", "flex-start").set("gap", "6px");
        Icon icon = iconType.create();
        icon.setSize("13px");
        icon.getStyle().set("color", "var(--ra-primary)").set("margin-top", "3px").set("flex-shrink", "0");

        Span text = new Span();
        Span lbl = new Span(label + ": ");
        lbl.getStyle().set("font-weight", "600").set("color", "var(--ra-text-dark)");
        Span val = new Span(value != null ? value : "");
        text.add(lbl, val);

        row.add(icon, text);
        return row;
    }

    private void loadInitialPublicMap() {
        resultBannerSlot.removeAll();
        disruptionCardsSlot.removeAll();
        mapCaption.setText(i18n.get("home.map.defaultCaption"));

        try {
            List<Event> activeEvents = eventService.searchPublicEvents(null, null, "ACTIVE", null, true);
            if (activeEvents.isEmpty()) {
                activeEvents = eventService.getRecentVerifiedEvents(8);
            }
            routeMap.setMarkers(activeEvents, true);
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get("home.map.errorLoad"));
        }
    }

    private void performRouteSearch() {
        String src = sourceInput.getValue();
        String dst = destinationInput.getValue();
        Locale locale = i18n.getCurrentLocale();

        try {
            lastSearchResult = routeSearchService.searchRoute(src, dst);
            renderRouteSearchOutcome(lastSearchResult, locale, true);
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "home.search.failed", ex.getMessage()));
        }
    }

    private void renderRouteSearchOutcome(RouteSearchResult result, Locale locale, boolean updateMap) {
        resultBannerSlot.removeAll();
        disruptionCardsSlot.removeAll();

        switch (result.getStatus()) {
            case UNABLE_TO_DETERMINE_ROUTE -> {
                if (updateMap) {
                    routeMap.clearRoute();
                    UiAlerts.showError(result.getMessage());
                }
                mapCaption.setText(i18n.get(locale, "home.search.unableCaption"));
                Div warn = new Div();
                warn.addClassNames("ra-status-banner", "ra-status-warning");
                warn.add(
                        new H3(i18n.get(locale, "home.search.unableTitle")),
                        new Paragraph(result.getMessage())
                );
                resultBannerSlot.add(warn);
            }
            case NO_DISRUPTIONS_FOUND -> {
                if (updateMap) {
                    routeMap.showRoute(result);
                }
                mapCaption.setText(i18n.get(locale, "home.search.clearCaption"));
                Div okBanner = new Div();
                okBanner.addClassNames("ra-status-banner", "ra-status-clear");
                okBanner.add(
                        new H3(i18n.get(locale, "home.search.clearTitle")),
                        new Paragraph(i18n.get(locale, "home.search.clearBody", buildRouteMetaSummary(result, locale))),
                        buildGoogleMapsRouteButton(result, locale),
                        buildRouteFeedbackStrip(result, locale)
                );
                resultBannerSlot.add(okBanner);
            }
            case DISRUPTIONS_FOUND -> {
                if (updateMap) {
                    routeMap.showRoute(result);
                }
                int count = result.getMatchedDisruptions().size();
                mapCaption.setText(i18n.get(locale, "home.search.foundCaption", count));
                Div alertBanner = new Div();
                alertBanner.addClassNames("ra-status-banner", "ra-status-alert");
                alertBanner.add(
                        new H3(i18n.get(locale, "home.search.foundTitle", count)),
                        new Paragraph(i18n.get(locale, "home.search.foundBody", buildRouteMetaSummary(result, locale)))
                );

                if (result.hasAlternativeRoute()) {
                    Div altNote = new Div();
                    altNote.addClassName("ra-alt-route-inline");
                    String deltaDist = String.format(Locale.ROOT, "%+.1f km", result.getAdditionalDistanceKm());
                    String deltaTime = String.format(Locale.ROOT, "%+d min", result.getAdditionalTravelMinutes());
                    altNote.setText(i18n.get(locale, "home.alt.available",
                            String.format(Locale.ROOT, "%.1f", result.getAlternativeDistanceKm()),
                            result.getAlternativeEstimatedMinutes(),
                            deltaDist,
                            deltaTime));
                    alertBanner.add(altNote);
                }

                alertBanner.add(buildGoogleMapsRouteButton(result, locale), buildRouteFeedbackStrip(result, locale));
                resultBannerSlot.add(alertBanner);

                for (MatchedDisruption match : result.getMatchedDisruptions()) {
                    disruptionCardsSlot.add(buildMatchedDisruptionCard(match, locale));
                }
            }
        }
    }

    private Div buildRouteFeedbackStrip(RouteSearchResult result, Locale locale) {
        Div strip = new Div();
        strip.addClassName("ra-inline-feedback-strip");

        String routeKey = result.getSourceLabel() + " -> " + result.getDestinationLabel();
        if (feedbackService.hasSubmittedRouteFeedback(routeKey)) {
            Span done = new Span(i18n.get(locale, "routeFeedback.thanks"));
            done.addClassNames("ra-badge", "status-approved");
            strip.add(done);
            return strip;
        }

        Span prompt = new Span(i18n.get(locale, "routeFeedback.prompt"));
        prompt.getStyle().set("font-weight", "600").set("font-size", "0.85rem");

        Button yesBtn = new Button(i18n.get(locale, "routeFeedback.yes"));
        Button partBtn = new Button(i18n.get(locale, "routeFeedback.partially"));
        Button noBtn = new Button(i18n.get(locale, "routeFeedback.no"));
        for (Button b : List.of(yesBtn, partBtn, noBtn)) {
            b.addClassName("ra-chip-btn");
        }

        yesBtn.addClickListener(e -> submitRouteFeedback(strip, routeKey, "Yes", locale));
        partBtn.addClickListener(e -> submitRouteFeedback(strip, routeKey, "Partially", locale));
        noBtn.addClickListener(e -> submitRouteFeedback(strip, routeKey, "No", locale));

        strip.add(prompt, yesBtn, partBtn, noBtn);
        return strip;
    }

    private void submitRouteFeedback(Div strip, String routeKey, String choice, Locale locale) {
        try {
            User user = sessionManager.getCurrentUser().orElse(null);
            SubmissionOutcome outcome = feedbackService.submitRouteFeedback(user, routeKey, choice);
            strip.removeAll();
            Span badge = new Span(outcome.pointsAwarded() > 0
                    ? i18n.get(locale, "routeFeedback.thanksPoints", outcome.pointsAwarded())
                    : i18n.get(locale, "routeFeedback.thanks"));
            badge.addClassNames("ra-badge", "status-approved");
            strip.add(badge);
        } catch (Exception ex) {
            UiAlerts.showError(ex.getMessage());
        }
    }

    private String buildRouteMetaSummary(RouteSearchResult result, Locale locale) {
        String mode = i18n.get(locale, result.isCorridorApproximation() ? "home.route.approx" : "home.route.road");
        String dist = String.format(Locale.ROOT, "%.1f", result.getRouteDistanceKm());
        return i18n.get(locale, "home.route.meta",
                result.getSourceLabel(),
                result.getDestinationLabel(),
                dist,
                result.getEstimatedTravelMinutes(),
                mode);
    }

    private Anchor buildGoogleMapsRouteButton(RouteSearchResult result, Locale locale) {
        String url = String.format(Locale.ROOT,
                "https://www.google.com/maps/dir/?api=1&origin=%f,%f&destination=%f,%f",
                result.getSourcePoint().lat(), result.getSourcePoint().lng(),
                result.getDestinationPoint().lat(), result.getDestinationPoint().lng());
        Anchor link = new Anchor(url, "");
        link.setTarget("_blank");
        link.getElement().setAttribute("rel", "noopener");
        Button btn = new Button(i18n.get(locale, "home.gmaps.openRoute"), VaadinIcon.EXTERNAL_LINK.create());
        btn.addClassName("ra-btn-gmaps");
        link.add(btn);
        return link;
    }

    private Div buildMatchedDisruptionCard(MatchedDisruption match, Locale locale) {
        Event ev = match.event();
        Div card = new Div();
        card.addClassNames("ra-card", "ra-card-hover");
        card.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "0.5rem")
                .set("border-left", "4px solid var(--ra-warning)");

        HorizontalLayout badges = new HorizontalLayout();
        badges.getStyle().set("flex-wrap", "wrap").set("gap", "0.4rem");
        long meters = Math.round(match.distanceFromRouteKm() * 1000);
        Span distanceBadge = new Span(i18n.get(locale, "home.distanceFromRoute", meters));
        distanceBadge.addClassNames("ra-badge", "level-high");

        badges.add(
                StatusBadge.forCategory(ev.getCategory()),
                StatusBadge.forEventLifecycle(ev.getLifecycleLabel(), ev.getStatus()),
                distanceBadge
        );

        H3 title = new H3(ev.getTitle());
        title.getStyle().set("margin", "0").set("font-size", "1.05rem").set("color", "var(--ra-text-dark)");

        String roadName = ev.getRoadClosure() != null && ev.getRoadClosure().getRoadName() != null
                ? ev.getRoadClosure().getRoadName()
                : i18n.get(locale, "common.unspecifiedRoad");

        Div details = new Div();
        details.getStyle().set("font-size", "0.87rem").set("color", "var(--ra-text-body)").set("line-height", "1.55");
        details.add(
                detailLine(i18n.get(locale, "common.affectedRoad"), roadName),
                detailLine(i18n.get(locale, "common.reportedLocation"), ev.getLocationName()),
                detailLine(i18n.get(locale, "common.dateTime"), ev.getStartTime().format(FMT) + " — " + ev.getEndTime().format(FMT)),
                detailLine(i18n.get(locale, "common.status"),
                        i18n.translateReportStatus(ev.getStatus()) + " (" + i18n.translateLifecycle(ev.getLifecycleLabel()) + ")")
        );

        Paragraph desc = new Paragraph(ev.getDescription());
        desc.getStyle().set("margin", "0.2rem 0").set("font-size", "0.88rem").set("color", "var(--ra-text-muted)");

        HorizontalLayout actions = new HorizontalLayout();
        actions.getStyle().set("gap", "0.5rem").set("flex-wrap", "wrap").set("margin-top", "0.25rem");

        Button detailsBtn = new Button(i18n.get(locale, "common.viewDetails"), VaadinIcon.EYE.create(),
                e -> UI.getCurrent().navigate(EventDetailsView.class, ev.getEventId()));
        detailsBtn.addClassName("ra-btn-primary");

        Button viewOnMapBtn = new Button(i18n.get(locale, "common.viewOnMap"), VaadinIcon.MAP_MARKER.create(),
                e -> UI.getCurrent().navigate(LiveMapView.class,
                        QueryParameters.simple(Map.of("eventId", String.valueOf(ev.getEventId())))));
        viewOnMapBtn.addClassName("ra-btn-accent");

        actions.add(detailsBtn, viewOnMapBtn);
        card.add(badges, title, details, desc, actions);
        return card;
    }

    private Div detailLine(String label, String value) {
        Div line = new Div();
        Span l = new Span(label + ": ");
        l.getStyle().set("font-weight", "700").set("color", "var(--ra-text-dark)");
        Span v = new Span(value != null ? value : "");
        line.add(l, v);
        return line;
    }

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "home.pageTitle"));
        }

        heroBadge.setText(i18n.get(locale, "app.badge.communityPowered"));
        heroHeadingPrefix.setText(i18n.get(locale, "hero.headingPrefix"));
        heroHeadingAccent.setText(i18n.get(locale, "hero.headingAccent"));
        heroHighlightSub.setText(i18n.get(locale, "hero.subtitle"));
        heroDescription.setText(i18n.get(locale, "hero.description"));
        heroCheckRouteBtn.setText(i18n.get(locale, "hero.btn.checkRoute"));
        heroExploreBtn.setText(i18n.get(locale, "hero.btn.exploreDisruptions"));

        searchSectionTitle.setText(i18n.get(locale, "home.title"));
        searchSectionSubtitle.setText(i18n.get(locale, "home.subtitle"));
        sourceMicroLabel.setText(i18n.get(locale, "home.source.label"));
        sourceInput.setPlaceholder(i18n.get(locale, "home.source.placeholder"));
        destMicroLabel.setText(i18n.get(locale, "home.destination.label"));
        destinationInput.setPlaceholder(i18n.get(locale, "home.destination.placeholder"));
        swapBtn.setText(i18n.get(locale, "home.swap"));
        swapBtn.getElement().setAttribute("title", i18n.get(locale, "home.swap.title"));
        searchRouteBtn.setText(i18n.get(locale, "home.searchBtn"));
        quickTestLabel.setText(i18n.get(locale, "home.quickTest"));
        resultsHeading.setText(i18n.get(locale, "home.results.heading"));

        if (lastSearchResult == null) {
            mapCaption.setText(i18n.get(locale, "home.map.defaultCaption"));
        }

        howTitle.setText(i18n.get(locale, "home.how.title"));
        howSubtitle.setText(i18n.get(locale, "home.how.subtitle"));
        step1Title.setText(i18n.get(locale, "home.how.step1.title"));
        step1Desc.setText(i18n.get(locale, "home.how.step1.desc"));
        step2Title.setText(i18n.get(locale, "home.how.step2.title"));
        step2Desc.setText(i18n.get(locale, "home.how.step2.desc"));
        step3Title.setText(i18n.get(locale, "home.how.step3.title"));
        step3Desc.setText(i18n.get(locale, "home.how.step3.desc"));

        recentTitle.setText(i18n.get(locale, "home.recent.title"));
        recentSubtitle.setText(i18n.get(locale, "home.recent.subtitle"));
        viewAllLink.setText(i18n.get(locale, "home.recent.viewAll") + " →");

        ctaTitle.setText(i18n.get(locale, "home.cta.title"));
        ctaSubtitle.setText(i18n.get(locale, "home.cta.subtitle"));
        ctaReportBtn.setText(i18n.get(locale, "home.cta.button"));
    }
}
