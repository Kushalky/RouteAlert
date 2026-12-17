package com.routealert.ui.views;

import com.routealert.enums.ReportStatus;
import com.routealert.model.Report;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.ReportService;
import com.routealert.ui.components.StatCard;
import com.routealert.ui.components.StatusBadge;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;

import java.io.ByteArrayInputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Personal dashboard for logged-in contributors showing submission metrics,
 * status tracking, admin remarks, and CSV export.
 */
@Route(value = "my-contributions", layout = MainLayout.class)
@PageTitle("My Contributions – RouteAlert")
public class MyContributionsView extends VerticalLayout {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    public MyContributionsView(ReportService reportService, SessionManager sessionManager) {
        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div container = new Div();
        container.addClassName("ra-container");

        User user = sessionManager.getCurrentUser().orElse(null);
        if (user == null) {
            add(container);
            return;
        }

        // Header
        HorizontalLayout headerRow = new HorizontalLayout();
        headerRow.setWidthFull();
        headerRow.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        headerRow.setAlignItems(FlexComponent.Alignment.CENTER);
        headerRow.getStyle().set("flex-wrap", "wrap").set("gap", "1rem").set("margin-bottom", "1.25rem");

        Div titleBox = new Div();
        H1 title = new H1(user.getDashboardTitle());
        title.addClassName("ra-page-title");
        Paragraph sub = new Paragraph("Track the verification status and admin remarks for every report you submitted.");
        sub.addClassName("ra-page-subtitle");
        titleBox.add(title, sub);

        HorizontalLayout actionBtns = new HorizontalLayout();
        Button newReportBtn = new Button("Report New Disruption", VaadinIcon.PLUS_CIRCLE.create(),
                e -> UI.getCurrent().navigate(ReportEventView.class));
        newReportBtn.addClassName("ra-btn-primary");

        StreamResource csvResource = new StreamResource("my-routealert-reports.csv",
                () -> new ByteArrayInputStream(reportService.exportUserReportsCsv(user.getUserId())));
        Anchor exportLink = new Anchor(csvResource, "");
        exportLink.getElement().setAttribute("download", true);
        Button exportBtn = new Button("Export CSV", VaadinIcon.DOWNLOAD.create());
        exportLink.add(exportBtn);

        actionBtns.add(exportLink, newReportBtn);
        headerRow.add(titleBox, actionBtns);

        // Stats
        try {
            Map<ReportStatus, Integer> counts = reportService.getUserReportSummaryCounts(user.getUserId());
            List<Report> reports = reportService.getReportsForUser(user.getUserId());

            int approved = counts.getOrDefault(ReportStatus.APPROVED, 0);
            int pending = counts.getOrDefault(ReportStatus.PENDING, 0);
            int rejected = counts.getOrDefault(ReportStatus.REJECTED, 0);
            int resolved = counts.getOrDefault(ReportStatus.RESOLVED, 0);

            Div statsGrid = new Div();
            statsGrid.addClassName("ra-grid-4");
            statsGrid.getStyle().set("margin-bottom", "1.5rem");
            statsGrid.add(
                    new StatCard("Total Submitted", reports.size(), "All-time reports", VaadinIcon.LIST, false),
                    new StatCard("Approved", approved, "Live on public map", VaadinIcon.CHECK_CIRCLE, false),
                    new StatCard("Pending Review", pending, "Awaiting admin check", VaadinIcon.CLOCK, true),
                    new StatCard("Resolved / Rejected", resolved + rejected,
                            resolved + " resolved • " + rejected + " rejected", VaadinIcon.INFO_CIRCLE, false)
            );

            // Submissions Grid
            Div tableCard = new Div();
            tableCard.addClassName("ra-card");

            Grid<Report> grid = new Grid<>(Report.class, false);
            grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
            grid.setWidthFull();
            grid.setAllRowsVisible(true);

            grid.addColumn(Report::getReportId).setHeader("Report ID").setAutoWidth(true);
            grid.addColumn(r -> r.getEventTitle() != null ? r.getEventTitle() : "Event #" + r.getEventId())
                    .setHeader("Event Title").setFlexGrow(2);
            grid.addColumn(r -> r.getSubmittedAt() != null ? r.getSubmittedAt().format(FMT) : "-")
                    .setHeader("Submitted Date").setAutoWidth(true);
            grid.addComponentColumn(r -> StatusBadge.forStatus(r.getReportStatus()))
                    .setHeader("Status").setAutoWidth(true);
            grid.addColumn(r -> r.getAdminRemarks() != null && !r.getAdminRemarks().isBlank() ? r.getAdminRemarks() : "—")
                    .setHeader("Admin Remarks").setFlexGrow(2);
            grid.addComponentColumn(r -> {
                Button btn = new Button("View Details", VaadinIcon.EYE.create());
                btn.setEnabled(r.getEventId() != null);
                btn.addClickListener(e -> UI.getCurrent().navigate(EventDetailsView.class, r.getEventId()));
                return btn;
            }).setHeader("Actions").setAutoWidth(true);

            grid.setItems(reports);
            tableCard.add(grid);

            container.add(headerRow, statsGrid, tableCard);
        } catch (Exception ex) {
            UiAlerts.showError("Unable to load your contributions: " + ex.getMessage());
            container.add(headerRow);
        }

        add(container, MainLayout.buildFooter());
    }
}
