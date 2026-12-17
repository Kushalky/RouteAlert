package com.routealert.ui.views;

import com.routealert.enums.EventType;
import com.routealert.model.Event;
import com.routealert.service.EventService;
import com.routealert.ui.components.LeafletMapComponent;
import com.routealert.ui.components.StatusBadge;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Full-viewport Google Maps-inspired Live Map view featuring a floating search pill,
 * quick category/timing filter chips, collapsible side info drawer, map style switcher
 * (Clean / Street / Satellite), and direct Google Maps handoff links.
 */
@Route(value = "map", layout = MainLayout.class)
@PageTitle("Live Map – RouteAlert")
public class LiveMapView extends VerticalLayout implements BeforeEnterObserver {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final EventService eventService;
    private final TextField searchField = new TextField();
    private final ComboBox<EventType> categoryFilter = new ComboBox<>();
    private String selectedLifecycle = "ALL";

    private final LeafletMapComponent mapComponent = new LeafletMapComponent(12.9716, 77.5946, 12, false);
    private final Div drawer = new Div();
    private final Div drawerList = new Div();
    private final Span drawerCounter = new Span();
    private final List<Button> lifecycleChips = new ArrayList<>();
    private final List<Button> layerButtons = new ArrayList<>();
    private boolean drawerCollapsed = false;
    private Long focusEventId;

    public LiveMapView(EventService eventService) {
        this.eventService = eventService;
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        mapComponent.enableFullViewportMode();

        Div shell = new Div();
        shell.addClassName("ra-gmaps-shell");

        // 1. Floating Google Maps-Style Top Search Pill + Quick Filter Chips
        Div topBar = buildFloatingTopBar();

        // 2. Collapsible Google Maps-Style Left Side Drawer
        Button reopenDrawerBtn = new Button("Show Disruptions", VaadinIcon.LIST.create());
        reopenDrawerBtn.addClassNames("ra-btn-primary", "ra-gmaps-drawer-toggle");
        reopenDrawerBtn.setVisible(false);

        drawer.addClassName("ra-gmaps-drawer");
        Div drawerHeader = new Div();
        drawerHeader.addClassName("ra-gmaps-drawer-header");

        HorizontalLayout drawerTitleRow = new HorizontalLayout();
        drawerTitleRow.setWidthFull();
        drawerTitleRow.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        drawerTitleRow.setAlignItems(FlexComponent.Alignment.CENTER);

        H3 drawerTitle = new H3("Verified Disruptions");
        drawerTitle.getStyle().set("margin", "0").set("font-size", "1.02rem").set("color", "#0f172a");

        Button collapseBtn = new Button(VaadinIcon.CLOSE_SMALL.create());
        collapseBtn.getElement().setAttribute("title", "Hide panel");
        collapseBtn.addClickListener(e -> {
            drawerCollapsed = true;
            drawer.addClassName("collapsed");
            reopenDrawerBtn.setVisible(true);
        });

        reopenDrawerBtn.addClickListener(e -> {
            drawerCollapsed = false;
            drawer.removeClassName("collapsed");
            reopenDrawerBtn.setVisible(false);
        });

        drawerTitleRow.add(drawerTitle, collapseBtn);
        drawerCounter.getStyle().set("display", "block").set("margin-top", "0.25rem")
                .set("font-size", "0.82rem").set("font-weight", "600").set("color", "#2563eb");

        drawerHeader.add(drawerTitleRow, drawerCounter);
        drawerList.addClassName("ra-gmaps-drawer-list");
        drawer.add(drawerHeader, drawerList);

        // 3. Floating Map Layer Switcher & My Location (bottom-right like Google Maps)
        Div layerBar = buildLayerBar();

        shell.add(mapComponent, topBar, drawer, reopenDrawerBtn, layerBar);
        add(shell);

        searchField.addValueChangeListener(e -> refreshMap());
        categoryFilter.addValueChangeListener(e -> refreshMap());
    }

    private Div buildFloatingTopBar() {
        Div topBar = new Div();
        topBar.addClassName("ra-gmaps-topbar");

        Div searchPill = new Div();
        searchPill.addClassName("ra-gmaps-search-pill");

        searchField.setPlaceholder("Search roads, areas, or events on RouteAlert...");
        searchField.setPrefixComponent(VaadinIcon.SEARCH.create());
        searchField.setClearButtonVisible(true);
        searchField.getStyle().set("flex", "1").set("min-width", "210px")
                .set("--lumo-contrast-10pct", "transparent");

        categoryFilter.setItems(EventType.values());
        categoryFilter.setItemLabelGenerator(EventType::getShortLabel);
        categoryFilter.setPlaceholder("All Categories");
        categoryFilter.setClearButtonVisible(true);
        categoryFilter.setWidth("185px");

        Button locateBtn = new Button(VaadinIcon.CROSSHAIRS.create());
        locateBtn.addClassName("ra-btn-gmaps");
        locateBtn.getElement().setAttribute("title", "Center on my current location");
        locateBtn.addClickListener(e -> mapComponent.locateUser());

        Button resetBtn = new Button("Reset", VaadinIcon.REFRESH.create(), e -> {
            searchField.clear();
            categoryFilter.clear();
            selectLifecycleChip("ALL");
            refreshMap();
        });
        resetBtn.addClassName("ra-btn-gmaps");

        searchPill.add(searchField, categoryFilter, locateBtn, resetBtn);

        // Quick Status Chips (like Google Maps Restaurants / Gas / Traffic chips)
        Div chips = new Div();
        chips.addClassName("ra-gmaps-chips");
        chips.add(
                createChip("All Verified", "ALL", true),
                createChip("Active Now", "ACTIVE", false),
                createChip("Upcoming", "UPCOMING", false),
                createChip("Resolved", "RESOLVED", false)
        );

        topBar.add(searchPill, chips);
        return topBar;
    }

    private Button createChip(String label, String statusKey, boolean defaultActive) {
        Button chip = new Button(label);
        chip.addClassName("ra-gmaps-chip");
        if (defaultActive) {
            chip.addClassName("active");
        }
        chip.addClickListener(e -> {
            selectLifecycleChip(statusKey);
            refreshMap();
        });
        lifecycleChips.add(chip);
        chip.getElement().setProperty("dataStatus", statusKey);
        return chip;
    }

    private void selectLifecycleChip(String statusKey) {
        this.selectedLifecycle = statusKey;
        for (Button chip : lifecycleChips) {
            String key = chip.getElement().getProperty("dataStatus", "ALL");
            if (statusKey.equals(key)) {
                chip.addClassName("active");
            } else {
                chip.removeClassName("active");
            }
        }
    }

    private Div buildLayerBar() {
        Div layerBar = new Div();
        layerBar.addClassName("ra-gmaps-layer-bar");

        Button roadBtn = createLayerBtn("Streets", "roadmap", true);
        Button cleanBtn = createLayerBtn("Light", "clean", false);
        Button satBtn = createLayerBtn("Satellite", "satellite", false);

        layerBar.add(roadBtn, cleanBtn, satBtn);
        return layerBar;
    }

    private Button createLayerBtn(String label, String styleKey, boolean active) {
        Button btn = new Button(label);
        btn.addClassName("ra-gmaps-chip");
        if (active) {
            btn.addClassName("active");
        }
        btn.addClickListener(e -> {
            for (Button b : layerButtons) {
                b.removeClassName("active");
            }
            btn.addClassName("active");
            mapComponent.setMapStyle(styleKey);
        });
        layerButtons.add(btn);
        return btn;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        List<String> qParams = event.getLocation().getQueryParameters().getParameters().get("q");
        if (qParams != null && !qParams.isEmpty()) {
            searchField.setValue(qParams.get(0));
        }
        focusEventId = null;
        List<String> idParams = event.getLocation().getQueryParameters().getParameters().get("eventId");
        if (idParams != null && !idParams.isEmpty()) {
            try {
                focusEventId = Long.parseLong(idParams.get(0));
            } catch (NumberFormatException ignored) {
                focusEventId = null;
            }
        }
        refreshMap();
    }

    private void refreshMap() {
        try {
            List<Event> events = eventService.searchPublicEvents(
                    searchField.getValue(),
                    categoryFilter.getValue(),
                    selectedLifecycle,
                    null,
                    true
            );
            mapComponent.setMarkers(events, true, focusEventId);
            drawerCounter.setText(events.size() + " verified disruption(s) in view");
            renderDrawerList(events);
        } catch (Exception ex) {
            UiAlerts.showError("Unable to load map disruptions: " + ex.getMessage());
        }
    }

    private void renderDrawerList(List<Event> events) {
        drawerList.removeAll();
        if (events.isEmpty()) {
            Div empty = new Div();
            empty.addClassName("ra-card");
            empty.getStyle().set("text-align", "center");
            empty.setText("No verified disruptions match your current filters.");
            drawerList.add(empty);
            return;
        }

        for (Event ev : events) {
            Div card = new Div();
            card.addClassNames("ra-card", "ra-card-hover");
            card.getStyle()
                    .set("padding", "0.9rem")
                    .set("display", "flex")
                    .set("flex-direction", "column")
                    .set("align-items", "center")
                    .set("text-align", "center")
                    .set("gap", "0.45rem");

            HorizontalLayout top = new HorizontalLayout(
                    StatusBadge.forCategory(ev.getCategory()),
                    StatusBadge.forEventLifecycle(ev.getLifecycleLabel(), ev.getStatus())
            );
            top.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
            top.getStyle().set("flex-wrap", "wrap").set("gap", "0.35rem");

            H3 title = new H3(ev.getTitle());
            title.getStyle().set("margin", "0").set("font-size", "0.96rem").set("color", "#0f172a");

            Span loc = new Span(ev.getLocationName());
            loc.getStyle().set("font-size", "0.81rem").set("color", "#475569");

            Span road = new Span("Road: " + (ev.getRoadClosure() != null ? ev.getRoadClosure().getRoadName() : "N/A"));
            road.getStyle().set("font-size", "0.81rem").set("color", "#334155").set("font-weight", "600");

            Span updated = new Span("Updated: " + (ev.getUpdatedAt() != null ? ev.getUpdatedAt().format(FMT) : "Recently"));
            updated.getStyle().set("font-size", "0.75rem").set("color", "#64748b");

            HorizontalLayout actions = new HorizontalLayout();
            actions.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
            actions.getStyle().set("flex-wrap", "wrap").set("gap", "0.4rem").set("margin-top", "0.2rem");

            Button focusBtn = new Button("Pin", VaadinIcon.LOCATION_ARROW.create());
            focusBtn.addClickListener(e -> mapComponent.focusCoordinates(ev.getLatitude(), ev.getLongitude(), 16));

            Button detailsBtn = new Button("Details", VaadinIcon.ARROW_RIGHT.create());
            detailsBtn.setIconAfterText(true);
            detailsBtn.addClassName("ra-btn-primary");
            detailsBtn.addClickListener(e -> UI.getCurrent().navigate(EventDetailsView.class, ev.getEventId()));

            String gmapsUrl = String.format("https://www.google.com/maps/search/?api=1&query=%f,%f",
                    ev.getLatitude(), ev.getLongitude());
            Anchor gmapsLink = new Anchor(gmapsUrl, "");
            gmapsLink.setTarget("_blank");
            gmapsLink.getElement().setAttribute("rel", "noopener");
            Button gmapsBtn = new Button("Google Maps", VaadinIcon.EXTERNAL_LINK.create());
            gmapsBtn.addClassName("ra-btn-gmaps");
            gmapsLink.add(gmapsBtn);

            actions.add(focusBtn, detailsBtn, gmapsLink);
            card.add(top, title, loc, road, updated, actions);
            drawerList.add(card);
        }
    }
}
