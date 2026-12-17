package com.routealert.ui.views;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.UserRole;
import com.routealert.model.DashboardStats;
import com.routealert.model.Event;
import com.routealert.model.Report;
import com.routealert.model.RoadClosure;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.AdminService;
import com.routealert.service.EventService;
import com.routealert.ui.components.StatCard;
import com.routealert.ui.components.StatusBadge;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Protected Administrator Dashboard for reviewing pending reports, investigating flags/duplicates,
 * editing event & alternative route details, resolving disruptions, and managing users.
 */
@Route(value = "admin", layout = MainLayout.class)
@PageTitle("Admin Dashboard – RouteAlert")
public class AdminDashboardView extends VerticalLayout {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final AdminService adminService;
    private final EventService eventService;
    private final SessionManager sessionManager;

    private final Div statsContainer = new Div();
    private final Div tabBody = new Div();
    private final Tabs tabs = new Tabs();

    private Tab pendingTab;
    private Tab allTab;
    private Tab flaggedTab;
    private Tab usersTab;

    public AdminDashboardView(AdminService adminService,
                              EventService eventService,
                              SessionManager sessionManager) {
        this.adminService = adminService;
        this.eventService = eventService;
        this.sessionManager = sessionManager;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div container = new Div();
        container.addClassName("ra-container");

        User currentUser = sessionManager.getCurrentUser().orElse(null);
        if (currentUser == null || !currentUser.canModerateReports()) {
            add(container);
            return;
        }

        Div header = new Div();
        header.addClassName("ra-page-header");
        H1 title = new H1(currentUser.getDashboardTitle());
        title.addClassName("ra-page-title");
        Paragraph sub = new Paragraph(
                "Verify community submissions, review flagged alerts, manage alternative routes, and administer user roles."
        );
        sub.addClassName("ra-page-subtitle");
        header.add(title, sub);

        statsContainer.addClassName("ra-grid-4");
        statsContainer.getStyle().set("margin-bottom", "1.5rem");

        pendingTab = new Tab("Pending Review");
        allTab = new Tab("All Reports");
        flaggedTab = new Tab("Flagged Investigations");
        usersTab = new Tab("Manage Users");
        tabs.add(pendingTab, allTab, flaggedTab, usersTab);
        tabs.setWidthFull();
        tabs.getStyle().set("margin-bottom", "1rem");

        tabs.addSelectedChangeListener(e -> renderActiveTab(currentUser));

        Div workspaceCard = new Div();
        workspaceCard.addClassName("ra-card");
        workspaceCard.add(tabs, tabBody);

        container.add(header, statsContainer, workspaceCard);
        add(container, MainLayout.buildFooter());

        refreshStats();
        renderActiveTab(currentUser);
    }

    private void refreshStats() {
        statsContainer.removeAll();
        try {
            DashboardStats stats = eventService.getPlatformStats();
            statsContainer.add(
                    new StatCard("Pending Verification", stats.getPendingReports(), "Awaiting admin action", VaadinIcon.CLOCK, true),
                    new StatCard("Active Closures", stats.getActiveRoadClosures(), "Currently live on map", VaadinIcon.WARNING, false),
                    new StatCard("Flagged Events", stats.getFlaggedEvents(), "Community accuracy flags", VaadinIcon.FLAG, true),
                    new StatCard("Registered Users", stats.getCommunityContributors(), "Contributors & admins", VaadinIcon.USERS, false)
            );
        } catch (Exception ex) {
            UiAlerts.showError("Unable to load admin statistics.");
        }
    }

    private void renderActiveTab(User admin) {
        tabBody.removeAll();
        Tab selected = tabs.getSelectedTab();
        try {
            if (selected == pendingTab) {
                tabBody.add(buildReportsGrid(admin, adminService.getPendingReports(admin), true));
            } else if (selected == allTab) {
                tabBody.add(buildReportsGrid(admin, adminService.getAllReports(admin), false));
            } else if (selected == flaggedTab) {
                tabBody.add(buildReportsGrid(admin, adminService.getFlaggedReports(admin), false));
            } else if (selected == usersTab) {
                tabBody.add(buildUsersGrid(admin, adminService.getAllUsers(admin)));
            }
        } catch (Exception ex) {
            UiAlerts.showError("Failed to load tab data: " + ex.getMessage());
        }
    }

    private Grid<Report> buildReportsGrid(User admin, List<Report> reports, boolean pendingView) {
        Grid<Report> grid = new Grid<>(Report.class, false);
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);

        grid.addColumn(Report::getReportId).setHeader("ID").setAutoWidth(true);
        grid.addComponentColumn(r -> {
            VerticalLayout cell = new VerticalLayout();
            cell.setPadding(false);
            cell.setSpacing(false);
            Span title = new Span(r.getEventTitle() != null ? r.getEventTitle() : "Event #" + r.getEventId());
            title.getStyle().set("font-weight", "600").set("color", "#0f172a");
            Span sub = new Span((r.getRoadName() != null ? r.getRoadName() : "") + " • "
                    + (r.getLocationName() != null ? r.getLocationName() : ""));
            sub.getStyle().set("font-size", "0.8rem").set("color", "#64748b");
            cell.add(title, sub);
            if (r.isPotentialDuplicate()) {
                Span dup = new Span("Potential Duplicate");
                dup.addClassNames("ra-badge", "level-high");
                dup.getStyle().set("margin-top", "0.25rem");
                cell.add(dup);
            }
            return cell;
        }).setHeader("Event & Road").setFlexGrow(2);

        grid.addColumn(r -> r.getReporterName() + " (" + r.getReporterEmail() + ")")
                .setHeader("Reporter").setFlexGrow(1);
        grid.addColumn(r -> r.getSubmittedAt() != null ? r.getSubmittedAt().format(FMT) : "-")
                .setHeader("Submitted").setAutoWidth(true);
        grid.addComponentColumn(r -> StatusBadge.forStatus(r.getReportStatus()))
                .setHeader("Status").setAutoWidth(true);
        grid.addColumn(r -> r.getConfirmationCount() + " / " + r.getFlagCount())
                .setHeader("Confirm / Flag").setAutoWidth(true);

        grid.addComponentColumn(r -> {
            HorizontalLayout actions = new HorizontalLayout();
            actions.getStyle().set("flex-wrap", "wrap").set("gap", "0.35rem");

            if (r.getReportStatus() == ReportStatus.PENDING || pendingView) {
                Button approve = new Button("Approve", VaadinIcon.CHECK.create(), e -> {
                    try {
                        adminService.approveReport(admin, r.getReportId(), "Verified and approved by administrator.");
                        UiAlerts.showSuccess("Report #" + r.getReportId() + " approved and published!");
                        refreshStats();
                        renderActiveTab(admin);
                    } catch (Exception ex) {
                        UiAlerts.showError(ex.getMessage());
                    }
                });
                approve.addClassName("ra-btn-primary");

                Button reject = new Button("Reject", VaadinIcon.CLOSE.create(), e -> openRejectDialog(admin, r));
                reject.addClassName("ra-btn-accent");
                actions.add(approve, reject);
            }

            if (r.getEventId() != null) {
                Button edit = new Button("Edit", VaadinIcon.EDIT.create(), e -> openEditEventDialog(admin, r.getEventId()));
                actions.add(edit);

                if (r.getReportStatus() == ReportStatus.APPROVED) {
                    Button resolve = new Button("Resolve", VaadinIcon.CHECK_CIRCLE.create(), e -> {
                        try {
                            adminService.markEventResolved(admin, r.getEventId(), "Marked resolved by administrator.");
                            UiAlerts.showSuccess("Event #" + r.getEventId() + " marked RESOLVED.");
                            refreshStats();
                            renderActiveTab(admin);
                        } catch (Exception ex) {
                            UiAlerts.showError(ex.getMessage());
                        }
                    });
                    actions.add(resolve);
                }

                Button view = new Button(VaadinIcon.EYE.create(),
                        e -> UI.getCurrent().navigate(EventDetailsView.class, r.getEventId()));
                view.getElement().setAttribute("title", "Open Event Details");
                actions.add(view);
            }

            return actions;
        }).setHeader("Moderation Actions").setFlexGrow(2);

        grid.setItems(reports);
        return grid;
    }

    private Grid<User> buildUsersGrid(User admin, List<User> users) {
        Grid<User> grid = new Grid<>(User.class, false);
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);

        grid.addColumn(User::getUserId).setHeader("User ID").setAutoWidth(true);
        grid.addColumn(User::getFullName).setHeader("Full Name").setFlexGrow(1);
        grid.addColumn(User::getEmail).setHeader("Email").setFlexGrow(1);
        grid.addColumn(u -> u.getPhone() != null ? u.getPhone() : "—").setHeader("Phone").setAutoWidth(true);
        grid.addColumn(u -> u.getRole().getDisplayName()).setHeader("Role").setAutoWidth(true);
        grid.addComponentColumn(u -> {
            ComboBox<UserRole> roleBox = new ComboBox<>();
            roleBox.setItems(UserRole.values());
            roleBox.setValue(u.getRole());
            roleBox.setWidth("160px");
            roleBox.addValueChangeListener(ev -> {
                if (ev.isFromClient() && ev.getValue() != null) {
                    try {
                        adminService.updateUserRole(admin, u.getUserId(), ev.getValue());
                        UiAlerts.showSuccess("Updated role for " + u.getFullName());
                        renderActiveTab(admin);
                    } catch (Exception ex) {
                        UiAlerts.showError(ex.getMessage());
                        roleBox.setValue(ev.getOldValue());
                    }
                }
            });
            return roleBox;
        }).setHeader("Change Role").setAutoWidth(true);

        grid.setItems(users);
        return grid;
    }

    private void openRejectDialog(User admin, Report report) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Reject Report #" + report.getReportId());
        dialog.setWidth("440px");

        TextArea remarksArea = new TextArea("Rejection Remarks (Required)");
        remarksArea.setWidthFull();
        remarksArea.setMinHeight("110px");
        remarksArea.setPlaceholder("Explain why this report could not be approved...");

        Button confirmReject = new Button("Confirm Rejection", e -> {
            try {
                adminService.rejectReport(admin, report.getReportId(), remarksArea.getValue());
                dialog.close();
                UiAlerts.showInfo("Report #" + report.getReportId() + " rejected.");
                refreshStats();
                renderActiveTab(admin);
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });
        confirmReject.addClassName("ra-btn-accent");

        Button cancel = new Button("Cancel", e -> dialog.close());
        dialog.add(remarksArea);
        dialog.getFooter().add(cancel, confirmReject);
        dialog.open();
    }

    private void openEditEventDialog(User admin, Long eventId) {
        Event ev = eventService.getEventDetails(eventId).orElse(null);
        if (ev == null) {
            UiAlerts.showError("Event details could not be loaded.");
            return;
        }
        RoadClosure rc = ev.getRoadClosure() != null ? ev.getRoadClosure() : new RoadClosure();

        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Edit Event & Alternative Route (#" + eventId + ")");
        dialog.setWidth("680px");
        dialog.setMaxWidth("95vw");

        TextField titleField = new TextField("Title", ev.getTitle(), "");
        ComboBox<EventType> categoryField = new ComboBox<>("Category", EventType.values());
        categoryField.setItemLabelGenerator(EventType::getDisplayName);
        categoryField.setValue(ev.getCategory());

        TextField locationField = new TextField("Location Name", ev.getLocationName(), "");
        TextField roadField = new TextField("Affected Road", rc.getRoadName() != null ? rc.getRoadName() : "", "");

        NumberField latField = new NumberField("Latitude");
        latField.setValue(ev.getLatitude());
        NumberField lngField = new NumberField("Longitude");
        lngField.setValue(ev.getLongitude());

        DateTimePicker startPicker = new DateTimePicker("Start Time", ev.getStartTime());
        DateTimePicker endPicker = new DateTimePicker("End Time", ev.getEndTime());

        ComboBox<DisruptionLevel> levelBox = new ComboBox<>("Disruption Level", DisruptionLevel.values());
        levelBox.setValue(rc.getDisruptionLevel() != null ? rc.getDisruptionLevel() : DisruptionLevel.MODERATE);

        TextField altRouteField = new TextField("Suggested Alternative Road",
                rc.getAlternativeRoute() != null ? rc.getAlternativeRoute() : "", "");
        TextArea descArea = new TextArea("Event Description", ev.getDescription(), "");
        TextArea altDescArea = new TextArea("Alternative Route Instructions",
                rc.getRouteDescription() != null ? rc.getRouteDescription() : "", "");

        FormLayout form = new FormLayout(
                titleField, categoryField,
                locationField, roadField,
                latField, lngField,
                startPicker, endPicker,
                levelBox, altRouteField,
                descArea, altDescArea
        );
        form.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("520px", 2)
        );
        form.setColspan(descArea, 2);
        form.setColspan(altDescArea, 2);

        Button saveBtn = new Button("Save Changes", e -> {
            try {
                ev.setTitle(titleField.getValue());
                ev.setCategory(categoryField.getValue());
                ev.setLocationName(locationField.getValue());
                ev.setLatitude(latField.getValue());
                ev.setLongitude(lngField.getValue());
                ev.setStartTime(startPicker.getValue());
                ev.setEndTime(endPicker.getValue());
                ev.setDescription(descArea.getValue());

                rc.setEventId(ev.getEventId());
                rc.setRoadName(roadField.getValue());
                rc.setDisruptionLevel(levelBox.getValue());
                rc.setAlternativeRoute(altRouteField.getValue());
                rc.setRouteDescription(altDescArea.getValue());

                adminService.updateEventDetails(admin, ev, rc);
                dialog.close();
                UiAlerts.showSuccess("Event #" + eventId + " updated successfully.");
                renderActiveTab(admin);
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });
        saveBtn.addClassName("ra-btn-primary");

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        dialog.add(form);
        dialog.getFooter().add(cancelBtn, saveBtn);
        dialog.open();
    }
}
