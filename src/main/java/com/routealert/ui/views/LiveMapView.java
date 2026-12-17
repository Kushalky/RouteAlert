package com.routealert.ui.views;

import com.routealert.enums.EventType;
import com.routealert.model.Event;
import com.routealert.service.EventService;
import com.routealert.service.I18nService;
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
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full-viewport Live Map view featuring a floating search pill, quick category/timing
 * filter chips, collapsible side info drawer, map style switcher, and Google Maps links.
 */
@Route(value = "map", layout = MainLayout.class)
public class LiveMapView extends VerticalLayout implements BeforeEnterObserver, LocaleChangeObserver, HasDynamicTitle {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final EventService eventService;
    private final I18nService i18n;
    private final TextField searchField = new TextField();
    private final ComboBox<EventType> categoryFilter = new ComboBox<>();
    private String selectedLifecycle = "ALL";

    private final LeafletMapComponent mapComponent = new LeafletMapComponent(12.9716, 77.5946, 12, false);
    private final Div drawer = new Div();
    private final Div drawerList = new Div();
    private final Span drawerCounter = new Span();
    private final H3 drawerTitle = new H3();
    private final Button reopenDrawerBtn = new Button("", VaadinIcon.LIST.create());
    private final Button collapseBtn = new Button(VaadinIcon.CLOSE_SMALL.create());
    private final Button locateBtn = new Button(VaadinIcon.CROSSHAIRS.create());
    private final Button resetBtn = new Button("", VaadinIcon.REFRESH.create());

    private final List<Button> lifecycleChips = new ArrayList<>();
    private final List<Button> layerButtons = new ArrayList<>();
    private Long focusEventId;
    private List<Event> lastEvents = List.of();

    public LiveMapView(EventService eventService, I18nService i18n) {
        this.eventService = eventService;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        mapComponent.enableFullViewportMode();

        Div shell = new Div();
        shell.addClassName("ra-gmaps-shell");

        Div topBar = buildFloatingTopBar();

        reopenDrawerBtn.addClassNames("ra-btn-primary", "ra-gmaps-drawer-toggle");
        reopenDrawerBtn.setVisible(false);

        drawer.addClassName("ra-gmaps-drawer");
        Div drawerHeader = new Div();
        drawerHeader.addClassName("ra-gmaps-drawer-header");

        HorizontalLayout drawerTitleRow = new HorizontalLayout();
        drawerTitleRow.setWidthFull();
        drawerTitleRow.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        drawerTitleRow.setAlignItems(FlexComponent.Alignment.CENTER);

        drawerTitle.getStyle().set("margin", "0").set("font-size", "1.02rem").set("color", "var(--ra-text-dark)");

        collapseBtn.addClickListener(e -> {
            drawer.addClassName("collapsed");
            reopenDrawerBtn.setVisible(true);
        });

        reopenDrawerBtn.addClickListener(e -> {
            drawer.removeClassName("collapsed");
            reopenDrawerBtn.setVisible(false);
        });

        drawerTitleRow.add(drawerTitle, collapseBtn);
        drawerCounter.getStyle().set("display", "block").set("margin-top", "0.25rem")
                .set("font-size", "0.82rem").set("font-weight", "600").set("color", "var(--ra-primary)");

        drawerHeader.add(drawerTitleRow, drawerCounter);
        drawerList.addClassName("ra-gmaps-drawer-list");
        drawer.add(drawerHeader, drawerList);

        Div layerBar = buildLayerBar();

        shell.add(mapComponent, topBar, drawer, reopenDrawerBtn, layerBar);
        add(shell);

        searchField.addValueChangeListener(e -> refreshMap());
        categoryFilter.addValueChangeListener(e -> refreshMap());

        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("map.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        Locale loc = i18n.localeForCode(event.getLocale().getLanguage());
        applyLocalizedTexts(loc);
        renderDrawerList(lastEvents, loc);
    }

    private Div buildFloatingTopBar() {
        Div topBar = new Div();
        topBar.addClassName("ra-gmaps-topbar");

        Div searchPill = new Div();
        searchPill.addClassName("ra-gmaps-search-pill");

        searchField.setPrefixComponent(VaadinIcon.SEARCH.create());
        searchField.setClearButtonVisible(true);
        searchField.getStyle().set("flex", "1").set("min-width", "210px")
                .set("--lumo-contrast-10pct", "transparent");

        categoryFilter.setItems(EventType.values());
        categoryFilter.setClearButtonVisible(true);
        categoryFilter.setWidth("185px");

        locateBtn.addClassName("ra-btn-gmaps");
        locateBtn.addClickListener(e -> mapComponent.locateUser());

        resetBtn.addClassName("ra-btn-gmaps");
        resetBtn.addClickListener(e -> {
            searchField.clear();
            categoryFilter.clear();
            selectLifecycleChip("ALL");
            refreshMap();
        });

        searchPill.add(searchField, categoryFilter, locateBtn, resetBtn);

        Div chips = new Div();
        chips.addClassName("ra-gmaps-chips");
        chips.add(
                createChip("ALL", true),
                createChip("ACTIVE", false),
                createChip("UPCOMING", false),
                createChip("RESOLVED", false)
        );

        topBar.add(searchPill, chips);
        return topBar;
    }

    private Button createChip(String statusKey, boolean defaultActive) {
        Button chip = new Button();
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

        Button roadBtn = createLayerBtn("roadmap", true);
        Button cleanBtn = createLayerBtn("clean", false);
        Button satBtn = createLayerBtn("satellite", false);

        layerBar.add(roadBtn, cleanBtn, satBtn);
        return layerBar;
    }

    private Button createLayerBtn(String styleKey, boolean active) {
        Button btn = new Button();
        btn.addClassName("ra-gmaps-chip");
        btn.getElement().setProperty("dataLayer", styleKey);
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

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "map.pageTitle"));
        }

        searchField.setPlaceholder(i18n.get(locale, "map.searchPlaceholder"));
        categoryFilter.setPlaceholder(i18n.get(locale, "map.allCategories"));
        categoryFilter.setItemLabelGenerator(type -> I18nService.trEventTypeShort(locale, type));
        categoryFilter.getDataProvider().refreshAll();

        locateBtn.getElement().setAttribute("title", i18n.get(locale, "map.locateTitle"));
        resetBtn.setText(i18n.get(locale, "common.reset"));
        reopenDrawerBtn.setText(i18n.get(locale, "map.showDisruptions"));
        drawerTitle.setText(i18n.get(locale, "map.verifiedDisruptions"));
        collapseBtn.getElement().setAttribute("title", i18n.get(locale, "map.hidePanel"));

        for (Button chip : lifecycleChips) {
            String key = chip.getElement().getProperty("dataStatus", "ALL");
            chip.setText(switch (key) {
                case "ACTIVE" -> i18n.get(locale, "map.activeNow");
                case "UPCOMING" -> i18n.get(locale, "map.upcoming");
                case "RESOLVED" -> i18n.get(locale, "map.resolved");
                default -> i18n.get(locale, "map.allVerified");
            });
        }

        for (Button layerBtn : layerButtons) {
            String layer = layerBtn.getElement().getProperty("dataLayer", "roadmap");
            layerBtn.setText(switch (layer) {
                case "clean" -> i18n.get(locale, "map.layer.light");
                case "satellite" -> i18n.get(locale, "map.layer.satellite");
                default -> i18n.get(locale, "map.layer.streets");
            });
        }

        drawerCounter.setText(i18n.get(locale, "map.visibleCount", lastEvents.size()));
    }

    private void refreshMap() {
        Locale locale = i18n.getCurrentLocale();
        try {
            List<Event> events = eventService.searchPublicEvents(
                    searchField.getValue(),
                    categoryFilter.getValue(),
                    selectedLifecycle,
                    null,
                    true
            );
            lastEvents = events;
            mapComponent.setMarkers(events, true, focusEventId);
            drawerCounter.setText(i18n.get(locale, "map.visibleCount", events.size()));
            renderDrawerList(events, locale);
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "map.loadError", ex.getMessage()));
        }
    }

    private void renderDrawerList(List<Event> events, Locale locale) {
        drawerList.removeAll();
        if (events.isEmpty()) {
            Div empty = new Div();
            empty.addClassName("ra-card");
            empty.getStyle().set("text-align", "center");
            empty.setText(i18n.get(locale, "map.emptyList"));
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
            title.getStyle().set("margin", "0").set("font-size", "0.96rem").set("color", "var(--ra-text-dark)");

            Span loc = new Span(ev.getLocationName());
            loc.getStyle().set("font-size", "0.81rem").set("color", "var(--ra-text-muted)");

            String roadValue = ev.getRoadClosure() != null && ev.getRoadClosure().getRoadName() != null
                    ? ev.getRoadClosure().getRoadName()
                    : i18n.get(locale, "common.unspecifiedRoad");
            Span road = new Span(i18n.get(locale, "common.affectedRoad") + ": " + roadValue);
            road.getStyle().set("font-size", "0.81rem").set("color", "var(--ra-text-body)").set("font-weight", "600");

            String updatedVal = ev.getUpdatedAt() != null ? ev.getUpdatedAt().format(FMT) : i18n.get(locale, "common.recently");
            Span updated = new Span(i18n.get(locale, "details.label.lastUpdated") + ": " + updatedVal);
            updated.getStyle().set("font-size", "0.75rem").set("color", "var(--ra-text-muted)");

            HorizontalLayout actions = new HorizontalLayout();
            actions.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
            actions.getStyle().set("flex-wrap", "wrap").set("gap", "0.4rem").set("margin-top", "0.2rem");

            Button focusBtn = new Button(i18n.get(locale, "common.viewOnMap"), VaadinIcon.LOCATION_ARROW.create());
            focusBtn.addClassName("ra-btn-secondary");
            focusBtn.addClickListener(e -> mapComponent.focusCoordinates(ev.getLatitude(), ev.getLongitude(), 16));

            Button detailsBtn = new Button(i18n.get(locale, "common.viewDetails"), VaadinIcon.ARROW_RIGHT.create());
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
