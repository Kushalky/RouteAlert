package com.routealert.ui.components;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;

/**
 * Clean KPI statistic card for dashboard summaries supporting Dark/Light CSS variables.
 */
public class StatCard extends Div {

    private final Span lbl;
    private final Span helper;

    public StatCard(String label, int value, String helperText, VaadinIcon iconType, boolean orangeAccent) {
        addClassName("ra-stat-card");
        if (orangeAccent) {
            addClassName("accent");
        }

        HorizontalLayout topRow = new HorizontalLayout();
        topRow.setWidthFull();
        topRow.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        topRow.setAlignItems(FlexComponent.Alignment.CENTER);

        lbl = new Span(label);
        lbl.addClassName("ra-stat-label");

        Icon icon = iconType.create();
        icon.setSize("20px");
        icon.getStyle().set("color", orangeAccent ? "var(--ra-warning)" : "var(--ra-primary)");

        topRow.add(lbl, icon);

        Div val = new Div();
        val.setText(String.valueOf(value));
        val.addClassName("ra-stat-value");

        helper = new Span(helperText);
        helper.getStyle().set("font-size", "0.82rem").set("color", "var(--ra-text-muted)");

        add(topRow, val, helper);
    }

    public void updateTexts(String label, String helperText) {
        lbl.setText(label);
        helper.setText(helperText);
    }
}
