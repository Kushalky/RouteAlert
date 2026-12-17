package com.routealert.ui.views;

import com.routealert.model.DashboardStats;
import com.routealert.model.Event;
import com.routealert.model.RouteSearchResult;
import com.routealert.model.RouteSearchResult.MatchedDisruption;
import com.routealert.service.EventService;
import com.routealert.service.RouteSearchService;
import com.routealert.ui.components.LeafletMapComponent;
import com.routealert.ui.components.StatCard;
import com.routealert.ui.components.StatusBadge;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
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
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Primary Home Page matching the clean RouteAlert dashboard layout:
 * stacked Source and Destination input containers, full-width Search Route CTA,
 * and a light blue-grey map & disruption results container below.
 */
@Route(value = "", layout = MainLayout.class)
@PageTitle("RouteAlert – Check Your Route")
public class HomeView extends VerticalLayout {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final RouteSearchService routeSearchService;
    private final EventService eventService;

    private final ComboBox<String> sourceInput = new ComboBox<>();
    private final ComboBox<String> destinationInput = new ComboBox<>();
    private final LeafletMapComponent routeMap = new LeafletMapComponent(12.9716, 77.5946, 12, false);
    private final Div resultBannerSlot = new Div();
    private final Div disruptionCardsSlot = new Div();
    private final Paragraph mapCaption = new Paragraph("Reported disruptions will appear here.");

    public HomeView(RouteSearchService routeSearchService, EventService eventService) {
        this.routeSearchService = routeSearchService;
        this.eventService = eventService;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div pageWrap = new Div();
        pageWrap.addClassName("ra-page-wrap");

        pageWrap.add(
                buildRouteSearchSection(),
                buildRouteResultsContainer(),
                buildStatsSection(),
                MainLayout.buildFooter()
        );

        add(pageWrap);
        loadInitialPublicMap();
    }

    private Div buildRouteSearchSection() {
        Div section = new Div();
        section.addClassName("ra-home-search-section");

        H1 title = new H1("Check your route");
        title.addClassName("ra-section-title");

        Paragraph subtitle = new Paragraph("Find reported road disruptions before you travel.");
        subtitle.addClassName("ra-section-subtitle");

        List<String> suggestedLocations = routeSearchService.getSuggestedLocations();

        // Container 1: SOURCE
        Div sourceCard = buildInputCard("SOURCE", "Enter starting location",
                sourceInput, suggestedLocations, "#16A34A", null);

        // Container 2: DESTINATION + inline Swap button
        Button swapBtn = new Button("Swap", VaadinIcon.EXCHANGE.create());
        swapBtn.addClassName("ra-inline-swap-btn");
        swapBtn.getElement().setAttribute("title", "Swap Source and Destination");
        swapBtn.addClickListener(e -> {
            String srcVal = sourceInput.getValue();
            String dstVal = destinationInput.getValue();
            sourceInput.setValue(dstVal);
            destinationInput.setValue(srcVal);
        });

        Div destinationCard = buildInputCard("DESTINATION", "Enter destination",
                destinationInput, suggestedLocations, "#EF4444", swapBtn);

        Button searchRouteBtn = new Button("Search Route");
        searchRouteBtn.addClassNames("ra-btn-primary", "ra-search-route-btn");
        searchRouteBtn.setWidthFull();
        searchRouteBtn.addClickListener(e -> performRouteSearch());

        // Compact quick-test chips
        HorizontalLayout quickRoutes = new HorizontalLayout();
        quickRoutes.addClassName("ra-quick-routes");
        quickRoutes.setAlignItems(FlexComponent.Alignment.CENTER);
        quickRoutes.getStyle().set("flex-wrap", "wrap").set("gap", "0.45rem").set("margin-top", "0.75rem");

        Span tryLabel = new Span("Quick test:");
        tryLabel.getStyle().set("font-size", "0.8rem").set("color", "#64748b").set("font-weight", "600");

        quickRoutes.add(
                tryLabel,
                quickRouteChip("Majestic → Hebbal", "Majestic (Kempegowda Bus Station), Bengaluru", "Hebbal Flyover, Bengaluru"),
                quickRouteChip("MG Road → Silk Board", "MG Road & Brigade Road Junction, Bengaluru", "Silk Board Junction, Bengaluru"),
                quickRouteChip("Electronic City → Whitefield", "Electronic City, Bengaluru", "Whitefield, Bengaluru")
        );

        section.add(title, subtitle, sourceCard, destinationCard, searchRouteBtn, quickRoutes);
        return section;
    }

    private Div buildInputCard(String microLabel,
                               String placeholder,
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

        Span label = new Span(microLabel);
        label.addClassName("ra-input-micro-label");
        labelRow.add(label);
        if (rightHeaderButton != null) {
            labelRow.add(rightHeaderButton);
        }

        comboBox.setItems(suggestions);
        comboBox.setAllowCustomValue(true);
        comboBox.addCustomValueSetListener(ev -> comboBox.setValue(ev.getDetail()));
        comboBox.setPlaceholder(placeholder);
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
        container.addClassName("ra-results-container");

        HorizontalLayout headingRow = new HorizontalLayout();
        headingRow.setPadding(false);
        headingRow.setSpacing(false);
        headingRow.setAlignItems(FlexComponent.Alignment.CENTER);
        headingRow.getStyle().set("gap", "0.5rem").set("margin-bottom", "0.85rem");

        Icon mapIcon = VaadinIcon.GLOBE.create();
        mapIcon.setSize("18px");
        mapIcon.getStyle().set("color", "#172B45");

        H2 heading = new H2("Route map and disruption results");
        heading.getStyle().set("margin", "0").set("font-size", "1.02rem")
                .set("font-weight", "700").set("color", "#172B45");

        headingRow.add(mapIcon, heading);

        routeMap.addClassName("ra-home-map");
        mapCaption.addClassName("ra-map-caption");
        disruptionCardsSlot.addClassName("ra-grid-2");

        container.add(headingRow, routeMap, mapCaption, resultBannerSlot, disruptionCardsSlot);
        return container;
    }

    private Div buildStatsSection() {
        DashboardStats stats = loadStatsSafely();
        Div grid = new Div();
        grid.addClassName("ra-grid-4");
        grid.getStyle().set("margin-top", "1.75rem").set("margin-bottom", "1.25rem");
        grid.add(
                new StatCard("Total Reported Events", stats.getTotalReportedEvents(), "Community submissions", VaadinIcon.LIST, false),
                new StatCard("Active Road Closures", stats.getActiveRoadClosures(), "Currently verified", VaadinIcon.WARNING, true),
                new StatCard("Community Contributors", stats.getCommunityContributors(), "Registered members", VaadinIcon.USERS, false),
                new StatCard("Verified Reports", stats.getVerifiedReports(), "Admin approved", VaadinIcon.CHECK_CIRCLE, true)
        );
        return grid;
    }

    private void loadInitialPublicMap() {
        resultBannerSlot.removeAll();
        disruptionCardsSlot.removeAll();
        mapCaption.setText("Reported disruptions will appear here.");

        try {
            List<Event> activeEvents = eventService.searchPublicEvents(null, null, "ACTIVE", null, true);
            if (activeEvents.isEmpty()) {
                activeEvents = eventService.getRecentVerifiedEvents(8);
            }
            routeMap.setMarkers(activeEvents, true);
        } catch (Exception ex) {
            UiAlerts.showError("Unable to load initial map markers.");
        }
    }

    private void performRouteSearch() {
        String src = sourceInput.getValue();
        String dst = destinationInput.getValue();

        resultBannerSlot.removeAll();
        disruptionCardsSlot.removeAll();

        try {
            RouteSearchResult result = routeSearchService.searchRoute(src, dst);

            switch (result.getStatus()) {
                case UNABLE_TO_DETERMINE_ROUTE -> {
                    routeMap.clearRoute();
                    mapCaption.setText("Unable to determine the route for the entered locations.");
                    Div warn = new Div();
                    warn.addClassNames("ra-status-banner", "ra-status-warning");
                    warn.add(
                            new H3("Unable to determine the route"),
                            new Paragraph(result.getMessage())
                    );
                    resultBannerSlot.add(warn);
                    UiAlerts.showError(result.getMessage());
                }
                case NO_DISRUPTIONS_FOUND -> {
                    routeMap.showRoute(result);
                    mapCaption.setText("Route mapped below. No community-reported disruptions were found along this path.");
                    Div okBanner = new Div();
                    okBanner.addClassNames("ra-status-banner", "ra-status-clear");
                    okBanner.add(
                            new H3("No reported disruptions found"),
                            new Paragraph(buildRouteMetaSummary(result)
                                    + " — No approved road disruptions were found near this route. "
                                    + "Note: RouteAlert reflects community reports and does not provide live traffic data."),
                            buildGoogleMapsRouteButton(result)
                    );
                    resultBannerSlot.add(okBanner);
                }
                case DISRUPTIONS_FOUND -> {
                    routeMap.showRoute(result);
                    mapCaption.setText(result.getMatchedDisruptions().size()
                            + " verified disruption(s) highlighted along your searched route.");
                    Div alertBanner = new Div();
                    alertBanner.addClassNames("ra-status-banner", "ra-status-alert");
                    alertBanner.add(
                            new H3(result.getMatchedDisruptions().size() + " Reported Disruption(s) Found Along This Route"),
                            new Paragraph(buildRouteMetaSummary(result)
                                    + " — Review affected roads and timings below before traveling."),
                            buildGoogleMapsRouteButton(result)
                    );
                    resultBannerSlot.add(alertBanner);

                    for (MatchedDisruption match : result.getMatchedDisruptions()) {
                        disruptionCardsSlot.add(buildMatchedDisruptionCard(match));
                    }
                }
            }
        } catch (Exception ex) {
            UiAlerts.showError("Route search failed: " + ex.getMessage());
        }
    }

    private String buildRouteMetaSummary(RouteSearchResult result) {
        String mode = result.isCorridorApproximation() ? "approx. corridor" : "road route";
        return String.format(Locale.ROOT,
                "%s → %s (%.1f km, ~%d min %s)",
                result.getSourceLabel(),
                result.getDestinationLabel(),
                result.getRouteDistanceKm(),
                result.getEstimatedTravelMinutes(),
                mode);
    }

    private Anchor buildGoogleMapsRouteButton(RouteSearchResult result) {
        String url = String.format(Locale.ROOT,
                "https://www.google.com/maps/dir/?api=1&origin=%f,%f&destination=%f,%f",
                result.getSourcePoint().lat(), result.getSourcePoint().lng(),
                result.getDestinationPoint().lat(), result.getDestinationPoint().lng());
        Anchor link = new Anchor(url, "");
        link.setTarget("_blank");
        link.getElement().setAttribute("rel", "noopener");
        Button btn = new Button("Open Route in Google Maps", VaadinIcon.EXTERNAL_LINK.create());
        btn.addClassName("ra-btn-gmaps");
        link.add(btn);
        return link;
    }

    private Div buildMatchedDisruptionCard(MatchedDisruption match) {
        Event ev = match.event();
        Div card = new Div();
        card.addClassNames("ra-card", "ra-card-hover");
        card.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "0.5rem")
                .set("border-left", "4px solid #ea580c");

        HorizontalLayout badges = new HorizontalLayout();
        badges.getStyle().set("flex-wrap", "wrap").set("gap", "0.4rem");
        Span distanceBadge = new Span(String.format(Locale.ROOT, "~%d m from route",
                Math.round(match.distanceFromRouteKm() * 1000)));
        distanceBadge.addClassNames("ra-badge", "level-high");

        badges.add(
                StatusBadge.forCategory(ev.getCategory()),
                StatusBadge.forEventLifecycle(ev.getLifecycleLabel(), ev.getStatus()),
                distanceBadge
        );

        H3 title = new H3(ev.getTitle());
        title.getStyle().set("margin", "0").set("font-size", "1.05rem").set("color", "#172B45");

        String roadName = ev.getRoadClosure() != null && ev.getRoadClosure().getRoadName() != null
                ? ev.getRoadClosure().getRoadName() : "Unspecified road";

        Div details = new Div();
        details.getStyle().set("font-size", "0.87rem").set("color", "#334155").set("line-height", "1.55");
        details.add(
                detailLine("Affected Road", roadName),
                detailLine("Reported Location", ev.getLocationName()),
                detailLine("Date & Time", ev.getStartTime().format(FMT) + " — " + ev.getEndTime().format(FMT)),
                detailLine("Status", ev.getStatus().getDisplayName() + " (" + ev.getLifecycleLabel() + ")")
        );

        Paragraph desc = new Paragraph(ev.getDescription());
        desc.getStyle().set("margin", "0.2rem 0").set("font-size", "0.88rem").set("color", "#475569");

        HorizontalLayout actions = new HorizontalLayout();
        actions.getStyle().set("gap", "0.5rem").set("flex-wrap", "wrap").set("margin-top", "0.25rem");

        Button detailsBtn = new Button("View Details", VaadinIcon.EYE.create(),
                e -> UI.getCurrent().navigate(EventDetailsView.class, ev.getEventId()));
        detailsBtn.addClassName("ra-btn-primary");

        Button viewOnMapBtn = new Button("View on Map", VaadinIcon.MAP_MARKER.create(),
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
        l.getStyle().set("font-weight", "700").set("color", "#172B45");
        Span v = new Span(value != null ? value : "");
        line.add(l, v);
        return line;
    }

    private DashboardStats loadStatsSafely() {
        try {
            return eventService.getPlatformStats();
        } catch (Exception ex) {
            return new DashboardStats();
        }
    }
}
