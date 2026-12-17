package com.routealert.ui.views;

import com.routealert.enums.EventType;
import com.routealert.model.Event;
import com.routealert.service.EventService;
import com.routealert.service.I18nService;
import com.routealert.ui.components.EventCard;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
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
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;

import java.util.List;
import java.util.Locale;

/**
 * Searchable, filterable directory displaying approved public road disruptions
 * with instant multilingual and Dark/Light theme support.
 */
@Route(value = "events", layout = MainLayout.class)
public class ExploreEventsView extends VerticalLayout implements BeforeEnterObserver, LocaleChangeObserver, HasDynamicTitle {

    private final EventService eventService;
    private final I18nService i18n;

    private final H1 title = new H1();
    private final Paragraph sub = new Paragraph();
    private final TextField searchField = new TextField();
    private final ComboBox<EventType> categoryFilter = new ComboBox<>();
    private final ComboBox<String> locationFilter = new ComboBox<>();
    private final DatePicker dateFilter = new DatePicker();
    private final ComboBox<String> lifecycleFilter = new ComboBox<>();
    private final ComboBox<String> sortFilter = new ComboBox<>();
    private final Button clearBtn = new Button("", VaadinIcon.REFRESH.create());
    private final Span countLabel = new Span();
    private final Div cardsGrid = new Div();

    private int lastResultCount = 0;

    public ExploreEventsView(EventService eventService, I18nService i18n) {
        this.eventService = eventService;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div container = new Div();
        container.addClassName("ra-page-wrap");

        Div header = new Div();
        header.addClassName("ra-page-header");
        title.addClassName("ra-section-title");
        sub.addClassName("ra-section-subtitle");
        header.add(title, sub);

        Div filterPanel = new Div();
        filterPanel.addClassName("ra-card");
        filterPanel.getStyle().set("margin-bottom", "1.25rem");

        searchField.setPrefixComponent(VaadinIcon.SEARCH.create());
        searchField.setClearButtonVisible(true);
        searchField.setWidth("230px");

        categoryFilter.setItems(EventType.values());
        categoryFilter.setItemLabelGenerator(i18n::translateEventType);
        categoryFilter.setClearButtonVisible(true);
        categoryFilter.setWidth("230px");

        locationFilter.setClearButtonVisible(true);
        locationFilter.setAllowCustomValue(true);
        locationFilter.addCustomValueSetListener(ev -> locationFilter.setValue(ev.getDetail()));
        locationFilter.setWidth("220px");

        dateFilter.setClearButtonVisible(true);
        dateFilter.setWidth("195px");

        lifecycleFilter.setItems("ALL", "ACTIVE", "UPCOMING", "RESOLVED");
        lifecycleFilter.setValue("ALL");
        lifecycleFilter.setWidth("205px");

        sortFilter.setItems("NEWEST", "UPCOMING");
        sortFilter.setValue("NEWEST");
        sortFilter.setWidth("220px");

        clearBtn.addClassName("ra-btn-secondary");
        clearBtn.addClickListener(e -> {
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
                .set("font-weight", "600").set("color", "var(--ra-text-body)");
        cardsGrid.addClassName("ra-grid-3");

        container.add(header, filterPanel, countLabel, cardsGrid, MainLayout.buildFooter());
        add(container);

        searchField.addValueChangeListener(e -> loadEvents());
        categoryFilter.addValueChangeListener(e -> loadEvents());
        locationFilter.addValueChangeListener(e -> loadEvents());
        dateFilter.addValueChangeListener(e -> loadEvents());
        lifecycleFilter.addValueChangeListener(e -> loadEvents());
        sortFilter.addValueChangeListener(e -> loadEvents());

        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("events.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        Locale loc = i18n.localeForCode(event.getLocale().getLanguage());
        applyLocalizedTexts(loc);
        loadEvents();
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

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "events.pageTitle"));
        }

        title.setText(i18n.get(locale, "events.title"));
        sub.setText(i18n.get(locale, "events.subtitle"));
        searchField.setLabel(i18n.get(locale, "events.filter.search"));
        searchField.setPlaceholder(i18n.get(locale, "events.filter.searchPlaceholder"));
        categoryFilter.setLabel(i18n.get(locale, "events.filter.category"));
        categoryFilter.setPlaceholder(i18n.get(locale, "events.filter.categoryPlaceholder"));
        categoryFilter.setItemLabelGenerator(type -> I18nService.trEventType(locale, type));
        categoryFilter.getDataProvider().refreshAll();

        locationFilter.setLabel(i18n.get(locale, "events.filter.location"));
        locationFilter.setPlaceholder(i18n.get(locale, "events.filter.locationPlaceholder"));
        dateFilter.setLabel(i18n.get(locale, "events.filter.date"));

        lifecycleFilter.setLabel(i18n.get(locale, "events.filter.status"));
        lifecycleFilter.setItemLabelGenerator(v -> switch (v) {
            case "ACTIVE" -> i18n.get(locale, "events.filter.statusActive");
            case "UPCOMING" -> i18n.get(locale, "events.filter.statusUpcoming");
            case "RESOLVED" -> i18n.get(locale, "events.filter.statusResolved");
            default -> i18n.get(locale, "events.filter.statusAll");
        });
        lifecycleFilter.getDataProvider().refreshAll();

        sortFilter.setLabel(i18n.get(locale, "events.filter.sort"));
        sortFilter.setItemLabelGenerator(v -> "UPCOMING".equals(v)
                ? i18n.get(locale, "events.filter.sortUpcoming")
                : i18n.get(locale, "events.filter.sortNewest"));
        sortFilter.getDataProvider().refreshAll();

        clearBtn.setText(i18n.get(locale, "common.clear"));
        countLabel.setText(i18n.get(locale, "events.count", lastResultCount));
    }

    private void loadEvents() {
        Locale locale = i18n.getCurrentLocale();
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
            lastResultCount = events.size();
            countLabel.setText(i18n.get(locale, "events.count", lastResultCount));
            if (events.isEmpty()) {
                Div empty = new Div();
                empty.addClassName("ra-card");
                empty.setText(i18n.get(locale, "events.empty"));
                cardsGrid.add(empty);
                return;
            }
            for (Event ev : events) {
                cardsGrid.add(new EventCard(ev));
            }
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "events.loadError", ex.getMessage()));
        }
    }
}
