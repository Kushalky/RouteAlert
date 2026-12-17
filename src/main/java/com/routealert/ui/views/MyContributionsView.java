package com.routealert.ui.views;

import com.routealert.enums.AchievementLevel;
import com.routealert.enums.ReportStatus;
import com.routealert.model.Report;
import com.routealert.model.RewardTransaction;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.I18nService;
import com.routealert.service.ReportService;
import com.routealert.service.RewardService;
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
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;

import java.io.ByteArrayInputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Personal profile & contributions dashboard showing RouteAlert Rewards (points, achievement
 * tier, transaction history) alongside submission metrics, status tracking, and CSV export.
 */
@Route(value = "my-contributions", layout = MainLayout.class)
public class MyContributionsView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final ReportService reportService;
    private final RewardService rewardService;
    private final SessionManager sessionManager;
    private final I18nService i18n;
    private final Div container = new Div();

    public MyContributionsView(ReportService reportService,
                               RewardService rewardService,
                               SessionManager sessionManager,
                               I18nService i18n) {
        this.reportService = reportService;
        this.rewardService = rewardService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();
        container.addClassName("ra-container");
        add(container, MainLayout.buildFooter());

        renderDashboard(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("contrib.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        renderDashboard(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void renderDashboard(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "contrib.pageTitle"));
        }

        container.removeAll();
        User user = sessionManager.getCurrentUser().orElse(null);
        if (user == null) {
            return;
        }

        HorizontalLayout headerRow = new HorizontalLayout();
        headerRow.setWidthFull();
        headerRow.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        headerRow.setAlignItems(FlexComponent.Alignment.CENTER);
        headerRow.getStyle().set("flex-wrap", "wrap").set("gap", "1rem").set("margin-bottom", "1.25rem");

        Div titleBox = new Div();
        H1 title = new H1(i18n.get(locale, "contrib.title"));
        title.addClassName("ra-page-title");
        Paragraph sub = new Paragraph(i18n.get(locale, "contrib.subtitle"));
        sub.addClassName("ra-page-subtitle");
        titleBox.add(title, sub);

        HorizontalLayout actionBtns = new HorizontalLayout();
        Button newReportBtn = new Button(i18n.get(locale, "contrib.newReportBtn"), VaadinIcon.PLUS_CIRCLE.create(),
                e -> UI.getCurrent().navigate(ReportEventView.class));
        newReportBtn.addClassName("ra-btn-primary");

        StreamResource csvResource = new StreamResource("my-routealert-reports.csv",
                () -> new ByteArrayInputStream(reportService.exportUserReportsCsv(user.getUserId())));
        Anchor exportLink = new Anchor(csvResource, "");
        exportLink.getElement().setAttribute("download", true);
        Button exportBtn = new Button(i18n.get(locale, "contrib.exportCsv"), VaadinIcon.DOWNLOAD.create());
        exportBtn.addClassName("ra-btn-secondary");
        exportLink.add(exportBtn);

        actionBtns.add(exportLink, newReportBtn);
        headerRow.add(titleBox, actionBtns);

        try {
            Map<ReportStatus, Integer> counts = reportService.getUserReportSummaryCounts(user.getUserId());
            List<Report> reports = reportService.getReportsForUser(user.getUserId());
            int totalPoints = rewardService.getUserTotalPoints(user.getUserId());
            AchievementLevel level = rewardService.getAchievementLevel(totalPoints);
            List<RewardTransaction> rewardTxs = rewardService.getTransactionHistory(user.getUserId());

            int approved = counts.getOrDefault(ReportStatus.APPROVED, 0);
            int pending = counts.getOrDefault(ReportStatus.PENDING, 0);
            int rejected = counts.getOrDefault(ReportStatus.REJECTED, 0);
            int resolved = counts.getOrDefault(ReportStatus.RESOLVED, 0);

            // Profile Rewards Banner Card
            Div rewardsCard = buildProfileRewardsBanner(totalPoints, approved + resolved, level, locale);

            Div statsGrid = new Div();
            statsGrid.addClassName("ra-grid-4");
            statsGrid.getStyle().set("margin-bottom", "1.5rem");
            statsGrid.add(
                    new StatCard(i18n.get(locale, "contrib.stat.total"), reports.size(),
                            i18n.get(locale, "contrib.stat.totalSub"), VaadinIcon.LIST, false),
                    new StatCard(i18n.get(locale, "contrib.stat.approved"), approved,
                            i18n.get(locale, "contrib.stat.approvedSub"), VaadinIcon.CHECK_CIRCLE, false),
                    new StatCard(i18n.get(locale, "contrib.stat.pending"), pending,
                            i18n.get(locale, "contrib.stat.pendingSub"), VaadinIcon.CLOCK, true),
                    new StatCard(i18n.get(locale, "contrib.stat.resolvedRejected"), resolved + rejected,
                            i18n.get(locale, "contrib.stat.resolvedRejectedSub", resolved, rejected),
                            VaadinIcon.INFO_CIRCLE, false)
            );

            // Contribution History Table
            Div tableCard = new Div();
            tableCard.addClassName("ra-card");
            tableCard.getStyle().set("margin-bottom", "1.5rem");

            H2 contribHeading = new H2(i18n.get(locale, "contrib.historyHeading"));
            contribHeading.addClassName("ra-subsection-title");
            contribHeading.getStyle().set("margin-bottom", "0.75rem");

            Grid<Report> grid = new Grid<>(Report.class, false);
            grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
            grid.setWidthFull();
            grid.setAllRowsVisible(true);

            grid.addColumn(Report::getReportId).setHeader(i18n.get(locale, "contrib.col.reportId")).setAutoWidth(true);
            grid.addColumn(r -> r.getEventTitle() != null ? r.getEventTitle() : "Event #" + r.getEventId())
                    .setHeader(i18n.get(locale, "contrib.col.eventTitle")).setFlexGrow(2);
            grid.addColumn(r -> r.getSubmittedAt() != null ? r.getSubmittedAt().format(FMT) : "-")
                    .setHeader(i18n.get(locale, "contrib.col.submittedDate")).setAutoWidth(true);
            grid.addComponentColumn(r -> StatusBadge.forStatus(r.getReportStatus()))
                    .setHeader(i18n.get(locale, "contrib.col.status")).setAutoWidth(true);
            grid.addColumn(r -> r.getAdminRemarks() != null && !r.getAdminRemarks().isBlank() ? r.getAdminRemarks() : "—")
                    .setHeader(i18n.get(locale, "contrib.col.remarks")).setFlexGrow(2);
            grid.addComponentColumn(r -> {
                Button btn = new Button(i18n.get(locale, "common.viewDetails"), VaadinIcon.EYE.create());
                btn.addClassName("ra-btn-secondary");
                btn.setEnabled(r.getEventId() != null);
                btn.addClickListener(e -> UI.getCurrent().navigate(EventDetailsView.class, r.getEventId()));
                return btn;
            }).setHeader(i18n.get(locale, "contrib.col.actions")).setAutoWidth(true);

            grid.setItems(reports);
            tableCard.add(contribHeading, grid);

            // Reward Transaction History Table
            Div txCard = new Div();
            txCard.addClassName("ra-card");
            H2 txHeading = new H2(i18n.get(locale, "rewards.tx.title"));
            txHeading.addClassName("ra-subsection-title");
            txHeading.getStyle().set("margin-bottom", "0.75rem");
            txCard.add(txHeading);

            if (rewardTxs.isEmpty()) {
                Span emptyTx = new Span(i18n.get(locale, "rewards.tx.empty"));
                emptyTx.getStyle().set("color", "var(--ra-text-muted)").set("font-size", "0.9rem");
                txCard.add(emptyTx);
            } else {
                Grid<RewardTransaction> txGrid = new Grid<>(RewardTransaction.class, false);
                txGrid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
                txGrid.setWidthFull();
                txGrid.setAllRowsVisible(true);
                txGrid.addColumn(t -> t.getCreatedAt() != null ? t.getCreatedAt().format(FMT) : "-")
                        .setHeader(i18n.get(locale, "rewards.tx.date")).setAutoWidth(true);
                txGrid.addColumn(t -> t.getActionType().getDisplayName())
                        .setHeader(i18n.get(locale, "rewards.tx.activity")).setAutoWidth(true);
                txGrid.addColumn(RewardTransaction::getDescription)
                        .setHeader(i18n.get(locale, "rewards.tx.desc")).setFlexGrow(2);
                txGrid.addComponentColumn(t -> {
                    Span b = new Span("+" + t.getPointsDelta());
                    b.addClassNames("ra-badge", "status-approved");
                    return b;
                }).setHeader(i18n.get(locale, "rewards.tx.points")).setAutoWidth(true);
                txGrid.setItems(rewardTxs);
                txCard.add(txGrid);
            }

            container.add(headerRow, rewardsCard, statsGrid, tableCard, txCard);
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "contrib.loadError", ex.getMessage()));
            container.add(headerRow);
        }
    }

    private Div buildProfileRewardsBanner(int totalPoints, int approvedCount, AchievementLevel level, Locale locale) {
        Div card = new Div();
        card.addClassName("ra-cta-card");
        card.getStyle().set("margin-bottom", "1.25rem");

        Div left = new Div();
        H2 heading = new H2(i18n.get(locale, "rewards.profileHeading"));
        heading.getStyle().set("margin", "0 0 0.35rem 0");

        AchievementLevel next = level.nextLevel();
        String progressText = next != null
                ? i18n.get(locale, "rewards.nextTier", next.getMinPoints() - totalPoints, next.getDisplayName())
                : i18n.get(locale, "rewards.maxTier");
        Paragraph summary = new Paragraph(
                totalPoints + " " + i18n.get(locale, "rewards.pointsUnit")
                        + "  •  " + approvedCount + " " + i18n.get(locale, "rewards.approvedReportsLabel")
                        + "  •  " + progressText
        );
        left.add(heading, summary);

        HorizontalLayout right = new HorizontalLayout();
        right.setAlignItems(FlexComponent.Alignment.CENTER);
        right.getStyle().set("gap", "0.65rem").set("flex-wrap", "wrap");

        Span tierBadge = new Span(level.getDisplayName());
        tierBadge.addClassNames("ra-badge", level.getBadgeCssClass());
        tierBadge.getStyle().set("font-size", "0.9rem").set("padding", "6px 14px");

        Button leaderboardBtn = new Button(i18n.get(locale, "rewards.viewLeaderboardBtn"), VaadinIcon.TROPHY.create(),
                e -> UI.getCurrent().navigate(RewardsView.class));
        leaderboardBtn.addClassName("ra-btn-secondary");

        right.add(tierBadge, leaderboardBtn);
        card.add(left, right);
        return card;
    }
}
