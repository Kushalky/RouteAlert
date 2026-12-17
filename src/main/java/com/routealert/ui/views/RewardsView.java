package com.routealert.ui.views;

import com.routealert.enums.AchievementLevel;
import com.routealert.model.LeaderboardEntry;
import com.routealert.model.RewardTransaction;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.I18nService;
import com.routealert.service.RewardService;
import com.routealert.ui.components.StatCard;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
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

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * RouteAlert Rewards & Community Leaderboard page displaying point allocation rules,
 * achievement tiers, personal points & ledger, and community rankings from MySQL.
 */
@Route(value = "rewards", layout = MainLayout.class)
public class RewardsView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final RewardService rewardService;
    private final SessionManager sessionManager;
    private final I18nService i18n;
    private final Div container = new Div();

    public RewardsView(RewardService rewardService, SessionManager sessionManager, I18nService i18n) {
        this.rewardService = rewardService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        container.addClassName("ra-page-wrap");
        add(container);

        renderPage(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("rewards.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        renderPage(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void renderPage(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "rewards.pageTitle"));
        }

        container.removeAll();

        Div header = new Div();
        header.addClassName("ra-page-header");
        H1 title = new H1(i18n.get(locale, "rewards.title"));
        title.addClassName("ra-section-title");
        Paragraph sub = new Paragraph(i18n.get(locale, "rewards.subtitle"));
        sub.addClassName("ra-section-subtitle");
        header.add(title, sub);

        // Point Rules Overview
        Div rulesGrid = new Div();
        rulesGrid.addClassName("ra-grid-4");
        rulesGrid.getStyle().set("margin-bottom", "1.25rem");
        rulesGrid.add(
                new StatCard(i18n.get(locale, "rewards.rule.approvedTitle"), 50,
                        i18n.get(locale, "rewards.rule.approvedDesc"), VaadinIcon.CHECK_CIRCLE, false),
                new StatCard(i18n.get(locale, "rewards.rule.confirmTitle"), 10,
                        i18n.get(locale, "rewards.rule.confirmDesc"), VaadinIcon.THUMBS_UP, false),
                new StatCard(i18n.get(locale, "rewards.rule.statusTitle"), 15,
                        i18n.get(locale, "rewards.rule.statusDesc"), VaadinIcon.ROAD, true),
                new StatCard(i18n.get(locale, "rewards.rule.feedbackTitle"), 5,
                        i18n.get(locale, "rewards.rule.feedbackDesc"), VaadinIcon.STAR, true)
        );

        // Personal Rewards Card (if signed in)
        Div myRewardsCard = buildPersonalRewardsCard(locale);

        // Community Leaderboard Card
        Div leaderboardCard = buildLeaderboardCard(locale);

        container.add(header, rulesGrid, myRewardsCard, leaderboardCard, MainLayout.buildFooter());
    }

    private Div buildPersonalRewardsCard(Locale locale) {
        Div card = new Div();
        card.addClassName("ra-card");
        card.getStyle().set("margin-bottom", "1.25rem");

        User user = sessionManager.getCurrentUser().orElse(null);
        if (user == null) {
            H2 h = new H2(i18n.get(locale, "rewards.myTitle"));
            h.addClassName("ra-subsection-title");
            Paragraph p = new Paragraph(i18n.get(locale, "rewards.signInPrompt"));
            p.getStyle().set("color", "var(--ra-text-muted)").set("margin", "0.35rem 0 0.85rem 0");
            Button signIn = new Button(i18n.get(locale, "nav.login"), VaadinIcon.SIGN_IN.create(),
                    e -> UI.getCurrent().navigate(LoginView.class));
            signIn.addClassName("ra-btn-primary");
            card.add(h, p, signIn);
            return card;
        }

        int points = rewardService.getUserTotalPoints(user.getUserId());
        AchievementLevel level = rewardService.getAchievementLevel(points);
        AchievementLevel next = level.nextLevel();

        HorizontalLayout top = new HorizontalLayout();
        top.setWidthFull();
        top.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        top.setAlignItems(FlexComponent.Alignment.CENTER);
        top.getStyle().set("flex-wrap", "wrap").set("gap", "0.75rem").set("margin-bottom", "0.85rem");

        Div left = new Div();
        H2 heading = new H2(i18n.get(locale, "rewards.myTitle") + " — " + user.getFullName());
        heading.addClassName("ra-subsection-title");
        String nextText = next != null
                ? i18n.get(locale, "rewards.nextTier", next.getMinPoints() - points, next.getDisplayName())
                : i18n.get(locale, "rewards.maxTier");
        Span progressSpan = new Span(nextText);
        progressSpan.getStyle().set("font-size", "0.86rem").set("color", "var(--ra-text-muted)");
        left.add(heading, progressSpan);

        HorizontalLayout badges = new HorizontalLayout();
        badges.setAlignItems(FlexComponent.Alignment.CENTER);
        badges.getStyle().set("gap", "0.5rem");
        Span ptsPill = new Span(points + " " + i18n.get(locale, "rewards.pointsUnit"));
        ptsPill.addClassNames("ra-badge", "badge-blue");
        ptsPill.getStyle().set("font-size", "0.9rem").set("padding", "5px 12px");

        Span tierBadge = new Span(level.getDisplayName());
        tierBadge.addClassNames("ra-badge", level.getBadgeCssClass());
        tierBadge.getStyle().set("font-size", "0.88rem").set("padding", "5px 12px");
        badges.add(ptsPill, tierBadge);

        top.add(left, badges);
        card.add(top);

        List<RewardTransaction> txs = rewardService.getTransactionHistory(user.getUserId());
        if (txs.isEmpty()) {
            Span empty = new Span(i18n.get(locale, "rewards.tx.empty"));
            empty.getStyle().set("color", "var(--ra-text-muted)").set("font-size", "0.9rem");
            card.add(empty);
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
                Span badge = new Span("+" + t.getPointsDelta());
                badge.addClassNames("ra-badge", "status-approved");
                return badge;
            }).setHeader(i18n.get(locale, "rewards.tx.points")).setAutoWidth(true);
            txGrid.setItems(txs);
            card.add(txGrid);
        }

        return card;
    }

    private Div buildLeaderboardCard(Locale locale) {
        Div card = new Div();
        card.addClassName("ra-card");

        H2 heading = new H2(i18n.get(locale, "rewards.leaderboard.title"));
        heading.addClassName("ra-subsection-title");
        Paragraph sub = new Paragraph(i18n.get(locale, "rewards.leaderboard.subtitle"));
        sub.getStyle().set("margin", "0.15rem 0 0.9rem 0").set("font-size", "0.88rem")
                .set("color", "var(--ra-text-muted)");

        List<LeaderboardEntry> entries = rewardService.getLeaderboard(20);
        Grid<LeaderboardEntry> grid = new Grid<>(LeaderboardEntry.class, false);
        grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES, GridVariant.LUMO_NO_BORDER);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);

        grid.addComponentColumn(e -> {
            Span rank = new Span("#" + e.getRank());
            rank.addClassNames("ra-badge", e.getRank() <= 3 ? "status-pending" : "badge-slate");
            return rank;
        }).setHeader(i18n.get(locale, "rewards.leaderboard.rank")).setAutoWidth(true);

        grid.addColumn(LeaderboardEntry::getFullName)
                .setHeader(i18n.get(locale, "rewards.leaderboard.username")).setFlexGrow(1);

        grid.addComponentColumn(e -> {
            Span pts = new Span(e.getTotalPoints() + " pts");
            pts.getStyle().set("font-weight", "700").set("color", "var(--ra-text-dark)");
            return pts;
        }).setHeader(i18n.get(locale, "rewards.leaderboard.points")).setAutoWidth(true);

        grid.addComponentColumn(e -> {
            Span lvl = new Span(e.getAchievementLevel().getDisplayName());
            lvl.addClassNames("ra-badge", e.getAchievementLevel().getBadgeCssClass());
            return lvl;
        }).setHeader(i18n.get(locale, "rewards.leaderboard.level")).setAutoWidth(true);

        grid.setItems(entries);
        card.add(heading, sub, grid);
        return card;
    }
}
