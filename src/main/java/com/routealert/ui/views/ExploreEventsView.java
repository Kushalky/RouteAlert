package com.routealert.ui.views;

import com.routealert.enums.EventType;
import com.routealert.model.Event;
import com.routealert.service.EventService;
import com.routealert.ui.components.EventCard;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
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

import java.util.List;

/**
 * Searchable, filterable directory displaying approved public road disruptions.
 * Pending and rejected reports remain hidden from public visitors.
 */
@Route(value = "events", layout = MainLayout.class)
@PageTitle("All Disruptions – RouteAlert")
public class ExploreEventsView extends VerticalLayout implements BeforeEnterObserver {

    private final EventService eventService;

    private final TextField searchField = new TextField("Search Event or Road");
    private final ComboBox<EventType> categoryFilter = new ComboBox<>("Category");
    private final ComboBox<String> locationFilter = new ComboBox<>("Location");
    private final DatePicker dateFilter = new DatePicker("Active On Date");
    private final ComboBox<String> lifecycleFilter = new ComboBox<>("Status");
    private final ComboBox<String> sortFilter = new ComboBox<>("Sort By");
    private final Span countLabel = new Span();
    private final Div cardsGrid = new Div();

    public ExploreEventsView(EventService eventService) {
        this.eventService = eventService;
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div container = new Div();
        container.addClassName("ra-page-wrap");

        Div header = new Div();
        header.addClassName("ra-page-header");
        H1 title = new H1("All Disruptions");
        title.addClassName("ra-section-title");
        Paragraph sub = new Paragraph(
                "Browse verified road closures, processions, rallies, and repair alerts. "
                        + "Filter by event name, affected road, category, location, or status."
        );
        sub.addClassName("ra-section-subtitle");
        header.add(title, sub);

        Div filterPanel = new Div();
        filterPanel.addClassName("ra-card");
        filterPanel.getStyle().set("margin-bottom", "1.25rem");

        searchField.setPlaceholder("Event name or road...");
        searchField.setPrefixComponent(VaadinIcon.SEARCH.create());
        searchField.setClearButtonVisible(true);
        searchField.setWidth("220px");

        categoryFilter.setItems(EventType.values());
        categoryFilter.setItemLabelGenerator(EventType::getDisplayName);
        categoryFilter.setPlaceholder("All Categories");
        categoryFilter.setClearButtonVisible(true);
        categoryFilter.setWidth("220px");

        locationFilter.setPlaceholder("All Locations");
        locationFilter.setClearButtonVisible(true);
        locationFilter.setAllowCustomValue(true);
        locationFilter.addCustomValueSetListener(ev -> locationFilter.setValue(ev.getDetail()));
        locationFilter.setWidth("210px");

        dateFilter.setClearButtonVisible(true);
        dateFilter.setWidth("165px");

        lifecycleFilter.setItems("ALL", "ACTIVE", "UPCOMING", "RESOLVED");
        lifecycleFilter.setItemLabelGenerator(v -> switch (v) {
            case "ACTIVE" -> "Active Now";
            case "UPCOMING" -> "Upcoming";
            case "RESOLVED" -> "Resolved";
            default -> "All Approved";
        });
        lifecycleFilter.setValue("ALL");
        lifecycleFilter.setWidth("165px");

        sortFilter.setItems("NEWEST", "UPCOMING");
        sortFilter.setItemLabelGenerator(v -> "UPCOMING".equals(v) ? "Upcoming Start Time" : "Newest Updated");
        sortFilter.setValue("NEWEST");
        sortFilter.setWidth("180px");

        Button clearBtn = new Button("Clear", VaadinIcon.REFRESH.create(), e -> {
            searchField.clear();
            categoryFilter.clear();
            locationFilter.clear();
            dateFilter.clear();
            lifecycleFilter.setValue("ALL");
            sortFilter.setValue("NEWEST");
            loadEvents();
        });

        HorizontalLayout filterRow = new HorizontalLayout(
                searchField, categoryFilter, locationFilter, dateFilter, lifecycleFilter, sortFilter, clearBtn
        );
        filterRow.setWidthFull();
        filterRow.setAlignItems(FlexComponent.Alignment.END);
        filterRow.getStyle().set("flex-wrap", "wrap").set("gap", "0.75rem");
        filterRow.setFlexGrow(1, searchField);

        filterPanel.add(filterRow);

        countLabel.getStyle().set("display", "block").set("margin-bottom", "0.85rem")
                .set("font-weight", "600").set("color", "#334155");
        cardsGrid.addClassName("ra-grid-3");

        container.add(header, filterPanel, countLabel, cardsGrid, MainLayout.buildFooter());
        add(container);

        searchField.addValueChangeListener(e -> loadEvents());
        categoryFilter.addValueChangeListener(e -> loadEvents());
        locationFilter.addValueChangeListener(e -> loadEvents());
        dateFilter.addValueChangeListener(e -> loadEvents());
        lifecycleFilter.addValueChangeListener(e -> loadEvents());
        sortFilter.addValueChangeListener(e -> loadEvents());
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        try {
            locationFilter.setItems(eventService.getDistinctPublicLocations());
        } catch (Exception ignored) {
            // Allow manual filtering even if locations query fails
        }

        List<String> qParams = event.getLocation().getQueryParameters().getParameters().get("q");
        if (qParams != null && !qParams.isEmpty()) {
            searchField.setValue(qParams.get(0));
            lifecycleFilter.setValue("ALL");
        }
        loadEvents();
    }

    private void loadEvents() {
        cardsGrid.removeAll();
        try {
            boolean upcomingFirst = "UPCOMING".equals(sortFilter.getValue());
            List<Event> events = eventService.searchPublicEvents(
                    searchField.getValue(),
                    categoryFilter.getValue(),
                    locationFilter.getValue(),
                    lifecycleFilter.getValue(),
                    dateFilter.getValue(),
                    upcomingFirst
            );
            countLabel.setText(events.size() + " verified disruption(s) found");
            if (events.isEmpty()) {
                Div empty = new Div();
                empty.addClassName("ra-card");
                empty.setText("No verified road disruptions match your selected filters.");
                cardsGrid.add(empty);
                return;
            }
            for (Event ev : events) {
                cardsGrid.add(new EventCard(ev));
            }
        } catch (Exception ex) {
            UiAlerts.showError("Unable to load disruptions: " + ex.getMessage());
        }
    }
}
