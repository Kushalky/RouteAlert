package com.routealert.ui.views;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.UserRole;
import com.routealert.model.DashboardStats;
import com.routealert.model.Event;
import com.routealert.model.Feedback;
import com.routealert.model.Report;
import com.routealert.model.RoadClosure;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.AdminService;
import com.routealert.service.EventService;
import com.routealert.service.I18nService;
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
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Protected Administrator Dashboard with report verification (+50 pts on approval),
 * flagged alerts review, user management, and submitted User Feedback inspection.
 */
@Route(value = "admin", layout = MainLayout.class)
public class AdminDashboardView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final AdminService adminService;
    private final EventService eventService;
    private final SessionManager sessionManager;
    private final I18nService i18n;

    private final H1 title = new H1();
    private final Paragraph sub = new Paragraph();
    private final Div statsContainer = new Div();
    private final Div tabBody = new Div();
    private final Tabs tabs = new Tabs();

    private final Tab pendingTab = new Tab();
    private final Tab allTab = new Tab();
    private final Tab flaggedTab = new Tab();
    private final Tab feedbackTab = new Tab();
    private final Tab usersTab = new Tab();

    public AdminDashboardView(AdminService adminService,
                              EventService eventService,
                              SessionManager sessionManager,
                              I18nService i18n) {
        this.adminService = adminService;
        this.eventService = eventService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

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
        title.addClassName("ra-page-title");
        sub.addClassName("ra-page-subtitle");
        header.add(title, sub);

        statsContainer.addClassName("ra-grid-4");
        statsContainer.getStyle().set("margin-bottom", "1.5rem");

        tabs.add(pendingTab, allTab, flaggedTab, feedbackTab, usersTab);
        tabs.setWidthFull();
        tabs.getStyle().set("margin-bottom", "1rem");
        tabs.addSelectedChangeListener(e -> renderActiveTab(currentUser));

        Div workspaceCard = new Div();
        workspaceCard.addClassName("ra-card");
        workspaceCard.add(tabs, tabBody);

        container.add(header, statsContainer, workspaceCard);
        add(container, MainLayout.buildFooter());

        applyLocalizedTexts(i18n.getCurrentLocale());
        refreshStats(i18n.getCurrentLocale());
        renderActiveTab(currentUser);
    }

    @Override
    public String getPageTitle() {
        return i18n.get("admin.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        User currentUser = sessionManager.getCurrentUser().orElse(null);
        if (currentUser == null || !currentUser.canModerateReports()) {
            return;
        }
        Locale loc = i18n.localeForCode(event.getLocale().getLanguage());
        applyLocalizedTexts(loc);
        refreshStats(loc);
        renderActiveTab(currentUser);
    }

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "admin.pageTitle"));
        }
        title.setText(i18n.get(locale, "admin.title"));
        sub.setText(i18n.get(locale, "admin.subtitle"));
        pendingTab.setLabel(i18n.get(locale, "admin.tab.pending"));
        allTab.setLabel(i18n.get(locale, "admin.tab.all"));
        flaggedTab.setLabel(i18n.get(locale, "admin.tab.flagged"));
        feedbackTab.setLabel(i18n.get(locale, "admin.tab.feedback"));
        usersTab.setLabel(i18n.get(locale, "admin.tab.users"));
    }

    private void refreshStats(Locale locale) {
        statsContainer.removeAll();
        try {
            DashboardStats stats = eventService.getPlatformStats();
            statsContainer.add(
                    new StatCard(i18n.get(locale, "admin.stat.pending"), stats.getPendingReports(),
                            i18n.get(locale, "admin.stat.pendingSub"), VaadinIcon.CLOCK, true),
                    new StatCard(i18n.get(locale, "admin.stat.active"), stats.getActiveRoadClosures(),
                            i18n.get(locale, "admin.stat.activeSub"), VaadinIcon.WARNING, false),
                    new StatCard(i18n.get(locale, "admin.stat.flagged"), stats.getFlaggedEvents(),
                            i18n.get(locale, "admin.stat.flaggedSub"), VaadinIcon.FLAG, true),
                    new StatCard(i18n.get(locale, "admin.stat.users"), stats.getCommunityContributors(),
                            i18n.get(locale, "admin.stat.usersSub"), VaadinIcon.USERS, false)
            );
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "admin.statsError"));
        }
    }

    private void renderActiveTab(User admin) {
        Locale locale = i18n.getCurrentLocale();
        tabBody.removeAll();
        Tab selected = tabs.getSelectedTab();
        try {
            if (selected == pendingTab) {
                tabBody.add(buildReportsGrid(admin, adminService.getPendingReports(admin), true, locale));
            } else if (selected == allTab) {
                tabBody.add(buildReportsGrid(admin, adminService.getAllReports(admin), false, locale));
            } else if (selected == flaggedTab) {
                tabBody.add(buildReportsGrid(admin, adminService.getFlaggedReports(admin), false, locale));
            } else if (selected == feedbackTab) {
                tabBody.add(buildFeedbackGrid(adminService.getAllFeedback(admin), locale));
            } else if (selected == usersTab) {
                tabBody.add(buildUsersGrid(admin, adminService.getAllUsers(admin), locale));
            }
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "admin.tabError", ex.getMessage()));
        }
    }

    private Grid<Feedback> buildFeedbackGrid(List<Feedback> entries, Locale locale) {
        Grid<Feedback> grid = new Grid<>(Feedback.class, false);
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);

        grid.addColumn(Feedback::getFeedbackId).setHeader(i18n.get(locale, "admin.col.id")).setAutoWidth(true);
        grid.addComponentColumn(f -> {
            Span badge = new Span(f.getFeedbackType().getDisplayName());
            badge.addClassNames("ra-badge", "badge-blue");
            return badge;
        }).setHeader(i18n.get(locale, "admin.feedback.col.type")).setAutoWidth(true);
        grid.addColumn(f -> f.getSubmitterName() != null ? f.getSubmitterName() : "Guest")
                .setHeader(i18n.get(locale, "admin.feedback.col.user")).setAutoWidth(true);
        grid.addColumn(f -> {
            StringBuilder sb = new StringBuilder();
            if (f.getRating() != null) {
                sb.append(f.getRating()).append("★ ");
            }
            if (f.getCategory() != null) {
                sb.append(f.getCategory());
            } else if (f.getChoiceValue() != null) {
                sb.append(f.getChoiceValue());
            }
            return sb.toString().trim();
        }).setHeader(i18n.get(locale, "admin.feedback.col.ratingChoice")).setAutoWidth(true);
        grid.addColumn(f -> f.getTargetRef() != null ? f.getTargetRef() : "—")
                .setHeader(i18n.get(locale, "admin.feedback.col.target")).setFlexGrow(1);
        grid.addColumn(f -> f.getCommentText() != null && !f.getCommentText().isBlank() ? f.getCommentText() : "—")
                .setHeader(i18n.get(locale, "admin.feedback.col.comment")).setFlexGrow(2);
        grid.addColumn(f -> f.getCreatedAt() != null ? f.getCreatedAt().format(FMT) : "-")
                .setHeader(i18n.get(locale, "admin.col.submitted")).setAutoWidth(true);

        grid.setItems(entries);
        return grid;
    }

    private Grid<Report> buildReportsGrid(User admin, List<Report> reports, boolean pendingView, Locale locale) {
        Grid<Report> grid = new Grid<>(Report.class, false);
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);

        grid.addColumn(Report::getReportId).setHeader(i18n.get(locale, "admin.col.id")).setAutoWidth(true);
        grid.addComponentColumn(r -> {
            VerticalLayout cell = new VerticalLayout();
            cell.setPadding(false);
            cell.setSpacing(false);
            Span evTitle = new Span(r.getEventTitle() != null ? r.getEventTitle() : "Event #" + r.getEventId());
            evTitle.getStyle().set("font-weight", "600").set("color", "var(--ra-text-dark)");
            Span subLine = new Span((r.getRoadName() != null ? r.getRoadName() : "") + " • "
                    + (r.getLocationName() != null ? r.getLocationName() : ""));
            subLine.getStyle().set("font-size", "0.8rem").set("color", "var(--ra-text-muted)");
            cell.add(evTitle, subLine);
            if (r.isPotentialDuplicate()) {
                Span dup = new Span(i18n.get(locale, "admin.duplicateBadge"));
                dup.addClassNames("ra-badge", "level-high");
                dup.getStyle().set("margin-top", "0.25rem");
                cell.add(dup);
            }
            return cell;
        }).setHeader(i18n.get(locale, "admin.col.eventRoad")).setFlexGrow(2);

        grid.addColumn(r -> r.getReporterName() + " (" + r.getReporterEmail() + ")")
                .setHeader(i18n.get(locale, "admin.col.reporter")).setFlexGrow(1);
        grid.addColumn(r -> r.getSubmittedAt() != null ? r.getSubmittedAt().format(FMT) : "-")
                .setHeader(i18n.get(locale, "admin.col.submitted")).setAutoWidth(true);
        grid.addComponentColumn(r -> StatusBadge.forStatus(r.getReportStatus()))
                .setHeader(i18n.get(locale, "admin.col.status")).setAutoWidth(true);
        grid.addColumn(r -> r.getConfirmationCount() + " / " + r.getFlagCount())
                .setHeader(i18n.get(locale, "admin.col.confirmFlag")).setAutoWidth(true);

        grid.addComponentColumn(r -> {
            HorizontalLayout actions = new HorizontalLayout();
            actions.getStyle().set("flex-wrap", "wrap").set("gap", "0.35rem");

            if (r.getReportStatus() == ReportStatus.PENDING || pendingView) {
                Button approve = new Button(i18n.get(locale, "admin.action.approve"), VaadinIcon.CHECK.create(), e -> {
                    try {
                        adminService.approveReport(admin, r.getReportId(), "Verified and approved by administrator.");
                        UiAlerts.showSuccess(i18n.get("admin.approveSuccess", r.getReportId()));
                        refreshStats(i18n.getCurrentLocale());
                        renderActiveTab(admin);
                    } catch (Exception ex) {
                        UiAlerts.showError(ex.getMessage());
                    }
                });
                approve.addClassName("ra-btn-primary");

                Button reject = new Button(i18n.get(locale, "admin.action.reject"), VaadinIcon.CLOSE.create(),
                        e -> openRejectDialog(admin, r));
                reject.addClassName("ra-btn-accent");
                actions.add(approve, reject);
            }

            if (r.getEventId() != null) {
                Button edit = new Button(i18n.get(locale, "admin.action.edit"), VaadinIcon.EDIT.create(),
                        e -> openEditEventDialog(admin, r.getEventId()));
                edit.addClassName("ra-btn-secondary");
                actions.add(edit);

                if (r.getReportStatus() == ReportStatus.APPROVED) {
                    Button resolve = new Button(i18n.get(locale, "admin.action.resolve"), VaadinIcon.CHECK_CIRCLE.create(), e -> {
                        try {
                            adminService.markEventResolved(admin, r.getEventId(), "Marked resolved by administrator.");
                            UiAlerts.showSuccess(i18n.get("admin.resolveSuccess", r.getEventId()));
                            refreshStats(i18n.getCurrentLocale());
                            renderActiveTab(admin);
                        } catch (Exception ex) {
                            UiAlerts.showError(ex.getMessage());
                        }
                    });
                    resolve.addClassName("ra-btn-secondary");
                    actions.add(resolve);
                }

                Button view = new Button(VaadinIcon.EYE.create(),
                        e -> UI.getCurrent().navigate(EventDetailsView.class, r.getEventId()));
                view.addClassName("ra-btn-secondary");
                view.getElement().setAttribute("title", i18n.get(locale, "admin.action.openDetails"));
                actions.add(view);
            }

            return actions;
        }).setHeader(i18n.get(locale, "admin.col.actions")).setFlexGrow(2);

        grid.setItems(reports);
        return grid;
    }

    private Grid<User> buildUsersGrid(User admin, List<User> users, Locale locale) {
        Grid<User> grid = new Grid<>(User.class, false);
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);

        grid.addColumn(User::getUserId).setHeader(i18n.get(locale, "admin.col.userId")).setAutoWidth(true);
        grid.addColumn(User::getFullName).setHeader(i18n.get(locale, "admin.col.fullName")).setFlexGrow(1);
        grid.addColumn(User::getEmail).setHeader(i18n.get(locale, "admin.col.email")).setFlexGrow(1);
        grid.addColumn(User::getRewardPoints).setHeader(i18n.get(locale, "rewards.leaderboard.points")).setAutoWidth(true);
        grid.addColumn(u -> i18n.translateRole(u.getRole())).setHeader(i18n.get(locale, "admin.col.role")).setAutoWidth(true);
        grid.addComponentColumn(u -> {
            ComboBox<UserRole> roleBox = new ComboBox<>();
            roleBox.setItems(UserRole.values());
            roleBox.setItemLabelGenerator(role -> i18n.translateRole(role));
            roleBox.setValue(u.getRole());
            roleBox.setWidth("175px");
            roleBox.addValueChangeListener(ev -> {
                if (ev.isFromClient() && ev.getValue() != null) {
                    try {
                        adminService.updateUserRole(admin, u.getUserId(), ev.getValue());
                        UiAlerts.showSuccess(i18n.get("admin.roleUpdated", u.getFullName()));
                        renderActiveTab(admin);
                    } catch (Exception ex) {
                        UiAlerts.showError(ex.getMessage());
                        roleBox.setValue(ev.getOldValue());
                    }
                }
            });
            return roleBox;
        }).setHeader(i18n.get(locale, "admin.col.changeRole")).setAutoWidth(true);

        grid.setItems(users);
        return grid;
    }

    private void openRejectDialog(User admin, Report report) {
        Locale locale = i18n.getCurrentLocale();
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(i18n.get(locale, "admin.rejectTitle", report.getReportId()));
        dialog.setWidth("440px");

        TextArea remarksArea = new TextArea(i18n.get(locale, "admin.rejectRemarks"));
        remarksArea.setWidthFull();
        remarksArea.setMinHeight("110px");
        remarksArea.setPlaceholder(i18n.get(locale, "admin.rejectPlaceholder"));

        Button confirmReject = new Button(i18n.get(locale, "admin.confirmRejection"), e -> {
            try {
                adminService.rejectReport(admin, report.getReportId(), remarksArea.getValue());
                dialog.close();
                UiAlerts.showInfo(i18n.get("admin.rejectInfo", report.getReportId()));
                refreshStats(i18n.getCurrentLocale());
                renderActiveTab(admin);
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });
        confirmReject.addClassName("ra-btn-accent");

        Button cancel = new Button(i18n.get(locale, "common.cancel"), e -> dialog.close());
        cancel.addClassName("ra-btn-secondary");
        dialog.add(remarksArea);
        dialog.getFooter().add(cancel, confirmReject);
        dialog.open();
    }

    private void openEditEventDialog(User admin, Long eventId) {
        Locale locale = i18n.getCurrentLocale();
        Event ev = eventService.getEventDetails(eventId).orElse(null);
        if (ev == null) {
            UiAlerts.showError(i18n.get(locale, "admin.editNotFound"));
            return;
        }
        RoadClosure rc = ev.getRoadClosure() != null ? ev.getRoadClosure() : new RoadClosure();

        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(i18n.get(locale, "admin.editTitle", eventId));
        dialog.setWidth("680px");
        dialog.setMaxWidth("95vw");

        TextField titleField = new TextField(i18n.get(locale, "report.field.title"), ev.getTitle(), "");
        ComboBox<EventType> categoryField = new ComboBox<>(i18n.get(locale, "report.field.category"), EventType.values());
        categoryField.setItemLabelGenerator(type -> I18nService.trEventType(locale, type));
        categoryField.setValue(ev.getCategory());

        TextField locationField = new TextField(i18n.get(locale, "report.field.location"), ev.getLocationName(), "");
        TextField roadField = new TextField(i18n.get(locale, "report.field.road"), rc.getRoadName() != null ? rc.getRoadName() : "", "");

        NumberField latField = new NumberField(i18n.get(locale, "report.field.latitude"));
        latField.setValue(ev.getLatitude());
        NumberField lngField = new NumberField(i18n.get(locale, "report.field.longitude"));
        lngField.setValue(ev.getLongitude());

        DateTimePicker startPicker = new DateTimePicker(i18n.get(locale, "report.field.startTime"), ev.getStartTime());
        DateTimePicker endPicker = new DateTimePicker(i18n.get(locale, "report.field.endTime"), ev.getEndTime());

        ComboBox<DisruptionLevel> levelBox = new ComboBox<>(i18n.get(locale, "report.field.level"), DisruptionLevel.values());
        levelBox.setItemLabelGenerator(level -> I18nService.trDisruptionLevel(locale, level));
        levelBox.setValue(rc.getDisruptionLevel() != null ? rc.getDisruptionLevel() : DisruptionLevel.MODERATE);

        TextField altRouteField = new TextField(i18n.get(locale, "report.field.altRoute"),
                rc.getAlternativeRoute() != null ? rc.getAlternativeRoute() : "", "");
        TextArea descArea = new TextArea(i18n.get(locale, "report.field.description"), ev.getDescription(), "");
        TextArea altDescArea = new TextArea(i18n.get(locale, "report.field.altDesc"),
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

        Button saveBtn = new Button(i18n.get(locale, "common.saveChanges"), e -> {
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
                UiAlerts.showSuccess(i18n.get("admin.editUpdated", eventId));
                renderActiveTab(admin);
            } catch (Exception ex) {
                UiAlerts.showError(ex.getMessage());
            }
        });
        saveBtn.addClassName("ra-btn-primary");

        Button cancelBtn = new Button(i18n.get(locale, "common.cancel"), e -> dialog.close());
        cancelBtn.addClassName("ra-btn-secondary");
        dialog.add(form);
        dialog.getFooter().add(cancelBtn, saveBtn);
        dialog.open();
    }
}
