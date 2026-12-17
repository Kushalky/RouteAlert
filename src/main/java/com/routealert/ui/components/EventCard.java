package com.routealert.ui.components;

import com.routealert.model.Event;
import com.routealert.service.I18nService;
import com.routealert.ui.views.EventDetailsView;
import com.routealert.ui.views.LiveMapView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.QueryParameters;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * Clean, scannable dashboard card displaying an approved/resolved disruption summary
 * with "View on Map" and "View Details" actions, supporting Dark/Light theme and i18n.
 * User-submitted event titles, descriptions, locations, and road names remain untranslated.
 */
public class EventCard extends Div implements LocaleChangeObserver {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final Event event;
    private final Span roadLabelSpan;
    private final Button mapBtn = new Button("", VaadinIcon.MAP_MARKER.create());
    private final Button detailsBtn = new Button("", VaadinIcon.ARROW_RIGHT.create());

    public EventCard(Event event) {
        this.event = event;
        addClassNames("ra-card", "ra-card-hover");
        getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("justify-content", "space-between")
                .set("gap", "0.75rem");

        HorizontalLayout badges = new HorizontalLayout();
        badges.setWidthFull();
        badges.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        badges.setAlignItems(FlexComponent.Alignment.CENTER);
        badges.getStyle().set("flex-wrap", "wrap").set("gap", "0.4rem");

        badges.add(
                StatusBadge.forCategory(event.getCategory()),
                StatusBadge.forEventLifecycle(event.getLifecycleLabel(), event.getStatus())
        );

        H3 title = new H3(event.getTitle());
        title.getStyle().set("margin", "0").set("font-size", "1.08rem").set("color", "var(--ra-text-dark)");

        String descText = event.getDescription() != null ? event.getDescription() : "";
        if (descText.length() > 140) {
            descText = descText.substring(0, 137) + "...";
        }
        Paragraph desc = new Paragraph(descText);
        desc.getStyle().set("margin", "0").set("font-size", "0.9rem")
                .set("color", "var(--ra-text-muted)").set("line-height", "1.55");

        Div meta = new Div();
        meta.getStyle().set("display", "flex").set("flex-direction", "column")
                .set("gap", "0.35rem").set("font-size", "0.85rem").set("color", "var(--ra-text-body)");

        String roadName = event.getRoadClosure() != null && event.getRoadClosure().getRoadName() != null
                ? event.getRoadClosure().getRoadName() : null;
        HorizontalLayout roadRow = metaRow(VaadinIcon.ROAD, roadName != null ? roadName : "");
        roadLabelSpan = (Span) roadRow.getComponentAt(1);

        meta.add(
                metaRow(VaadinIcon.MAP_MARKER, event.getLocationName()),
                roadRow,
                metaRow(VaadinIcon.CLOCK, event.getStartTime().format(FMT) + " — " + event.getEndTime().format(FMT))
        );

        HorizontalLayout footer = new HorizontalLayout();
        footer.setWidthFull();
        footer.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        footer.setAlignItems(FlexComponent.Alignment.CENTER);
        footer.getStyle().set("padding-top", "0.65rem")
                .set("border-top", "1px solid var(--ra-border)")
                .set("gap", "0.5rem").set("flex-wrap", "wrap");

        mapBtn.addClassName("ra-btn-secondary");
        mapBtn.addClickListener(e -> UI.getCurrent().navigate(LiveMapView.class,
                QueryParameters.simple(Map.of("eventId", String.valueOf(event.getEventId())))));

        detailsBtn.setIconAfterText(true);
        detailsBtn.addClassName("ra-btn-primary");
        detailsBtn.addClickListener(e -> UI.getCurrent().navigate(EventDetailsView.class, event.getEventId()));

        footer.add(mapBtn, detailsBtn);

        Div body = new Div(badges, title, desc, meta);
        body.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.65rem");

        add(body, footer);
        applyTexts(I18nService.resolveActiveLocale());
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        applyTexts(event.getLocale());
    }

    private void applyTexts(Locale locale) {
        mapBtn.setText(I18nService.tr(locale, "common.viewOnMap"));
        detailsBtn.setText(I18nService.tr(locale, "common.viewDetails"));
        if (event.getRoadClosure() == null || event.getRoadClosure().getRoadName() == null) {
            roadLabelSpan.setText(I18nService.tr(locale, "common.localStreet"));
        }
    }

    private HorizontalLayout metaRow(VaadinIcon iconType, String text) {
        Icon icon = iconType.create();
        icon.setSize("14px");
        icon.getStyle().set("color", "var(--ra-primary)").set("flex-shrink", "0");
        Span label = new Span(text != null ? text : "");
        HorizontalLayout row = new HorizontalLayout(icon, label);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        row.setSpacing(false);
        row.getStyle().set("gap", "0.45rem");
        return row;
    }
}
