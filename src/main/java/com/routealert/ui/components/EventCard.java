package com.routealert.ui.components;

import com.routealert.model.Event;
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
import com.vaadin.flow.router.QueryParameters;

import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Clean, scannable dashboard card displaying an approved/resolved disruption summary
 * with "View on Map" and "View Details" actions.
 */
public class EventCard extends Div {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    public EventCard(Event event) {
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
        title.getStyle().set("margin", "0").set("font-size", "1.08rem").set("color", "#172B45");

        String descText = event.getDescription() != null ? event.getDescription() : "";
        if (descText.length() > 140) {
            descText = descText.substring(0, 137) + "...";
        }
        Paragraph desc = new Paragraph(descText);
        desc.getStyle().set("margin", "0").set("font-size", "0.9rem").set("color", "#475569").set("line-height", "1.55");

        Div meta = new Div();
        meta.getStyle().set("display", "flex").set("flex-direction", "column")
                .set("gap", "0.35rem").set("font-size", "0.85rem").set("color", "#334155");

        meta.add(
                metaRow(VaadinIcon.MAP_MARKER, event.getLocationName()),
                metaRow(VaadinIcon.ROAD, event.getRoadClosure() != null ? event.getRoadClosure().getRoadName() : "Local street"),
                metaRow(VaadinIcon.CLOCK, event.getStartTime().format(FMT) + " — " + event.getEndTime().format(FMT))
        );

        HorizontalLayout footer = new HorizontalLayout();
        footer.setWidthFull();
        footer.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        footer.setAlignItems(FlexComponent.Alignment.CENTER);
        footer.getStyle().set("padding-top", "0.65rem").set("border-top", "1px solid #f1f5f9")
                .set("gap", "0.5rem").set("flex-wrap", "wrap");

        Button mapBtn = new Button("View on Map", VaadinIcon.MAP_MARKER.create());
        mapBtn.addClassName("ra-btn-secondary");
        mapBtn.addClickListener(e -> UI.getCurrent().navigate(LiveMapView.class,
                QueryParameters.simple(Map.of("eventId", String.valueOf(event.getEventId())))));

        Button detailsBtn = new Button("View Details", VaadinIcon.ARROW_RIGHT.create());
        detailsBtn.setIconAfterText(true);
        detailsBtn.addClassName("ra-btn-primary");
        detailsBtn.addClickListener(e -> UI.getCurrent().navigate(EventDetailsView.class, event.getEventId()));

        footer.add(mapBtn, detailsBtn);

        Div body = new Div(badges, title, desc, meta);
        body.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.65rem");

        add(body, footer);
    }

    private HorizontalLayout metaRow(VaadinIcon iconType, String text) {
        Icon icon = iconType.create();
        icon.setSize("14px");
        icon.getStyle().set("color", "#2450E8").set("flex-shrink", "0");
        Span label = new Span(text != null ? text : "");
        HorizontalLayout row = new HorizontalLayout(icon, label);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        row.setSpacing(false);
        row.getStyle().set("gap", "0.45rem");
        return row;
    }
}
