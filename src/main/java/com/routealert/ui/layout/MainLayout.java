package com.routealert.ui.layout;

import com.routealert.model.Notification;
import com.routealert.model.User;
import com.routealert.security.AuthService;
import com.routealert.security.SessionManager;
import com.routealert.service.FeedbackService;
import com.routealert.service.I18nService;
import com.routealert.service.NotificationService;
import com.routealert.service.RouteAlertAiService;
import com.routealert.ui.components.RouteAlertChatWidget;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.views.AdminDashboardView;
import com.routealert.ui.views.ExploreEventsView;
import com.routealert.ui.views.FeedbackView;
import com.routealert.ui.views.HomeView;
import com.routealert.ui.views.InfoPageView;
import com.routealert.ui.views.LoginView;
import com.routealert.ui.views.MyContributionsView;
import com.routealert.ui.views.RegisterView;
import com.routealert.ui.views.ReportEventView;
import com.routealert.ui.views.RewardsView;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.JavaScript;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Footer;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.router.RouterLink;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Main application shell structured with a fixed top navy header (containing Theme Toggle
 * & Language Selector), a 280px VerticalLayout left sidebar, and a flexible main content area.
 */
@StyleSheet("https://unpkg.com/leaflet@1.9.4/dist/leaflet.css")
@StyleSheet("context://styles/main.css")
@JavaScript("https://unpkg.com/leaflet@1.9.4/dist/leaflet.js")
@JavaScript("context://scripts/map.js")
public class MainLayout extends VerticalLayout implements RouterLayout, AfterNavigationObserver, LocaleChangeObserver {

    private static final DateTimeFormatter NOTIF_FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final SessionManager sessionManager;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final I18nService i18n;

    private final VerticalLayout sidebar = new VerticalLayout();
    private final Div backdrop = new Div();
    private final Div mainContent = new Div();
    private final Map<Class<? extends Component>, RouterLink> navLinksByTarget = new LinkedHashMap<>();

    // Header interactive controls
    private final Span communityBadge = new Span();
    private final Select<String> languageSelect = new Select<>();
    private final Button themeToggleBtn = new Button();
    private Button notifBtn;

    // Sidebar translatable text nodes
    private Span accountLabel;
    private Span userRoleLabel;
    private Button logoutBtn;
    private final Map<Class<? extends Component>, Span> navTextByTarget = new LinkedHashMap<>();

    private boolean drawerOpen = false;
    private boolean syncingLanguageSelect = false;

    public MainLayout(SessionManager sessionManager,
                      AuthService authService,
                      NotificationService notificationService,
                      I18nService i18n,
                      RouteAlertAiService aiService,
                      FeedbackService feedbackService) {
        this.sessionManager = sessionManager;
        this.authService = authService;
        this.notificationService = notificationService;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();
        addClassName("ra-app-shell");

        HorizontalLayout topHeader = buildTopHeader();

        buildSidebar();
        backdrop.addClassName("ra-sidebar-backdrop");
        backdrop.addClickListener(e -> setDrawerOpen(false));

        mainContent.addClassName("ra-main-content");

        HorizontalLayout shellBody = new HorizontalLayout(sidebar, mainContent);
        shellBody.addClassName("ra-shell-body");
        shellBody.setPadding(false);
        shellBody.setSpacing(false);
        shellBody.setWidthFull();
        shellBody.setFlexGrow(1, mainContent);

        RouteAlertChatWidget aiChatWidget = new RouteAlertChatWidget(aiService, feedbackService, sessionManager, i18n);

        add(topHeader, backdrop, shellBody, aiChatWidget);
        applyLocalizedTexts(i18n.getCurrentLocale());
        refreshThemeButtonVisual(i18n.getCurrentTheme(), i18n.getCurrentLocale());
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        String currentTheme = i18n.getCurrentTheme();
        String currentLang = i18n.getCurrentLanguageCode();
        attachEvent.getUI().getPage().executeJs(
                "const savedTheme = localStorage.getItem('routealert.theme');" +
                "const savedLang = localStorage.getItem('routealert.lang');" +
                "const activeTheme = savedTheme === 'dark' ? 'dark' : (savedTheme === 'light' ? 'light' : $0);" +
                "document.documentElement.setAttribute('data-theme', activeTheme);" +
                "if ((savedTheme && savedTheme !== $0) || (savedLang && savedLang !== $1)) {" +
                "  $2.$server.syncStoredPreferences(activeTheme, savedLang || $1);" +
                "}",
                currentTheme, currentLang, getElement()
        );
    }

    @ClientCallable
    public void syncStoredPreferences(String storedTheme, String storedLang) {
        if (storedTheme != null && !storedTheme.equals(i18n.getCurrentTheme())) {
            i18n.setCurrentTheme(storedTheme);
            refreshThemeButtonVisual(i18n.getCurrentTheme(), i18n.getCurrentLocale());
        }
        if (storedLang != null) {
            String normalized = i18n.normalizeCode(storedLang);
            if (!normalized.equals(i18n.getCurrentLanguageCode())) {
                i18n.setCurrentLanguage(normalized);
                syncingLanguageSelect = true;
                languageSelect.setValue(normalized);
                syncingLanguageSelect = false;
            }
        }
    }

    @Override
    public void showRouterLayoutContent(HasElement content) {
        mainContent.getElement().removeAllChildren();
        if (content != null) {
            mainContent.getElement().appendChild(content.getElement());
        }
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        setDrawerOpen(false);
        String path = event.getLocation().getPath();
        navLinksByTarget.forEach((targetClass, link) -> {
            String routeUrl = link.getHref();
            boolean isMatch = routeUrl.equals(path) || (routeUrl.isEmpty() && path.isEmpty());
            if (isMatch) {
                link.addClassName("ra-sidebar-active");
            } else {
                link.removeClassName("ra-sidebar-active");
            }
        });
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        Locale loc = i18n.localeForCode(event.getLocale().getLanguage());
        applyLocalizedTexts(loc);
        refreshThemeButtonVisual(i18n.getCurrentTheme(), loc);
    }

    private void setDrawerOpen(boolean open) {
        this.drawerOpen = open;
        if (open) {
            sidebar.addClassName("open");
            backdrop.addClassName("visible");
        } else {
            sidebar.removeClassName("open");
            backdrop.removeClassName("visible");
        }
    }

    private HorizontalLayout buildTopHeader() {
        HorizontalLayout header = new HorizontalLayout();
        header.addClassName("ra-header");
        header.setWidthFull();
        header.setPadding(false);
        header.setSpacing(false);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setAlignItems(FlexComponent.Alignment.CENTER);

        HorizontalLayout leftGroup = new HorizontalLayout();
        leftGroup.setAlignItems(FlexComponent.Alignment.CENTER);
        leftGroup.setPadding(false);
        leftGroup.setSpacing(false);
        leftGroup.getStyle().set("gap", "0.65rem");

        Button mobileMenuBtn = new Button(VaadinIcon.MENU.create());
        mobileMenuBtn.addClassName("ra-mobile-menu-btn");
        mobileMenuBtn.getElement().setAttribute("aria-label", "Toggle navigation sidebar");
        mobileMenuBtn.addClickListener(e -> setDrawerOpen(!drawerOpen));

        RouterLink brand = new RouterLink(HomeView.class);
        brand.addClassName("ra-brand");
        Span brandIcon = new Span(VaadinIcon.LOCATION_ARROW.create());
        brandIcon.addClassName("ra-brand-icon");
        Span brandName = new Span("RouteAlert");
        brand.add(brandIcon, brandName);

        leftGroup.add(mobileMenuBtn, brand);

        HorizontalLayout rightGroup = new HorizontalLayout();
        rightGroup.setAlignItems(FlexComponent.Alignment.CENTER);
        rightGroup.setPadding(false);
        rightGroup.setSpacing(false);
        rightGroup.getStyle().set("gap", "0.55rem");

        communityBadge.addClassName("ra-community-pill");

        // Language selector (English, Kannada, Hindi, Tamil) - instant UI locale update without reload
        languageSelect.addClassName("ra-header-lang-select");
        languageSelect.setItems(i18n.getSupportedLanguageCodes());
        languageSelect.setItemLabelGenerator(i18n::getLanguageDisplayName);
        syncingLanguageSelect = true;
        languageSelect.setValue(i18n.getCurrentLanguageCode());
        syncingLanguageSelect = false;
        languageSelect.addValueChangeListener(e -> {
            if (!syncingLanguageSelect && e.getValue() != null) {
                String code = i18n.normalizeCode(e.getValue());
                i18n.setCurrentLanguage(code);
                UI.getCurrent().getPage().executeJs(
                        "localStorage.setItem('routealert.lang', $0);" +
                        "document.cookie = 'routealert_lang=' + $0 + ';path=/;max-age=31536000;SameSite=Lax';",
                        code
                );
            }
        });

        // Theme toggle button (Sun / Moon) - instant switch without reload
        themeToggleBtn.addClassName("ra-theme-toggle-btn");
        themeToggleBtn.addClickListener(e -> toggleTheme());

        rightGroup.add(communityBadge, languageSelect, themeToggleBtn);

        Optional<User> currentUser = sessionManager.getCurrentUser();
        if (currentUser.isPresent()) {
            User user = currentUser.get();
            int unread = safeUnreadCount(user.getUserId());
            notifBtn = new Button(unread > 0 ? String.valueOf(unread) : "", VaadinIcon.BELL.create());
            notifBtn.addClassName("ra-btn-outline-light");
            notifBtn.addClickListener(e -> openNotificationsDialog(user));
            rightGroup.add(notifBtn);
        }

        header.add(leftGroup, rightGroup);
        return header;
    }

    private void toggleTheme() {
        String nextTheme = "dark".equals(i18n.getCurrentTheme()) ? "light" : "dark";
        i18n.setCurrentTheme(nextTheme);
        refreshThemeButtonVisual(nextTheme, i18n.getCurrentLocale());
        UI.getCurrent().getPage().executeJs(
                "document.documentElement.setAttribute('data-theme', $0);" +
                "localStorage.setItem('routealert.theme', $0);" +
                "document.cookie = 'routealert_theme=' + $0 + ';path=/;max-age=31536000;SameSite=Lax';",
                nextTheme
        );
    }

    private void refreshThemeButtonVisual(String theme, Locale locale) {
        boolean isDark = "dark".equals(theme);
        themeToggleBtn.setIcon(isDark ? VaadinIcon.SUN_O.create() : VaadinIcon.MOON_O.create());
        String tooltip = i18n.get(locale, isDark ? "app.theme.toLight" : "app.theme.toDark");
        themeToggleBtn.getElement().setAttribute("title", tooltip);
        themeToggleBtn.getElement().setAttribute("aria-label", tooltip);
    }

    private void buildSidebar() {
        sidebar.addClassName("ra-sidebar");
        sidebar.setPadding(false);
        sidebar.setSpacing(false);
        sidebar.setWidth(null);

        VerticalLayout primaryNav = new VerticalLayout();
        primaryNav.addClassName("ra-sidebar-section");
        primaryNav.setPadding(false);
        primaryNav.setSpacing(false);
        primaryNav.setWidthFull();

        primaryNav.add(
                sidebarLink("nav.home", VaadinIcon.HOME, HomeView.class),
                sidebarLink("nav.addDisruption", VaadinIcon.PLUS_CIRCLE, ReportEventView.class),
                sidebarLink("nav.allDisruptions", VaadinIcon.ROAD, ExploreEventsView.class),
                sidebarLink("nav.rewards", VaadinIcon.TROPHY, RewardsView.class),
                sidebarLink("nav.feedback", VaadinIcon.COMMENT_ELLIPSIS, FeedbackView.class)
        );

        Hr divider = new Hr();
        divider.addClassName("ra-sidebar-divider");

        VerticalLayout accountSection = new VerticalLayout();
        accountSection.addClassName("ra-sidebar-section");
        accountSection.setPadding(false);
        accountSection.setSpacing(false);
        accountSection.setWidthFull();

        accountLabel = new Span();
        accountLabel.addClassName("ra-sidebar-heading");
        accountSection.add(accountLabel);

        Optional<User> currentUser = sessionManager.getCurrentUser();
        if (currentUser.isPresent()) {
            User user = currentUser.get();
            Div userCard = new Div();
            userCard.addClassName("ra-sidebar-user-card");
            Span name = new Span(user.getFullName());
            name.addClassName("ra-sidebar-user-name");
            userRoleLabel = new Span();
            userRoleLabel.addClassName("ra-sidebar-user-role");
            userCard.add(name, userRoleLabel);
            accountSection.add(userCard);

            accountSection.add(sidebarLink("nav.myContributions", VaadinIcon.LIST, MyContributionsView.class));
            if (user.canModerateReports()) {
                accountSection.add(sidebarLink("nav.adminDashboard", VaadinIcon.SHIELD, AdminDashboardView.class));
            }

            logoutBtn = new Button("", VaadinIcon.SIGN_OUT.create());
            logoutBtn.addClassName("ra-sidebar-logout-btn");
            logoutBtn.setWidthFull();
            logoutBtn.addClickListener(e -> {
                authService.logout();
                UI.getCurrent().getPage().setLocation("/");
            });
            accountSection.add(logoutBtn);
        } else {
            accountSection.add(
                    sidebarLink("nav.login", VaadinIcon.SIGN_IN, LoginView.class),
                    sidebarLink("nav.register", VaadinIcon.USER, RegisterView.class)
            );
        }

        sidebar.add(primaryNav, divider, accountSection);
    }

    private RouterLink sidebarLink(String i18nKey, VaadinIcon iconType, Class<? extends Component> target) {
        RouterLink link = new RouterLink(target);
        link.addClassName("ra-sidebar-link");
        Icon icon = iconType.create();
        icon.setSize("18px");
        icon.addClassName("ra-sidebar-icon");
        Span text = new Span(i18n.get(i18nKey));
        link.add(icon, text);
        navLinksByTarget.put(target, link);
        navTextByTarget.put(target, text);
        return link;
    }

    private void applyLocalizedTexts(Locale locale) {
        communityBadge.setText(i18n.get(locale, "app.badge.communityPowered"));
        languageSelect.getElement().setAttribute("aria-label", i18n.get(locale, "app.language.label"));
        languageSelect.getElement().setAttribute("title", i18n.get(locale, "app.language.label"));

        syncingLanguageSelect = true;
        languageSelect.setValue(i18n.normalizeCode(locale.getLanguage()));
        syncingLanguageSelect = false;

        if (notifBtn != null) {
            notifBtn.getElement().setAttribute("title", i18n.get(locale, "notif.buttonTitle"));
        }
        if (accountLabel != null) {
            accountLabel.setText(i18n.get(locale, "nav.account"));
        }
        setNavText(HomeView.class, i18n.get(locale, "nav.home"));
        setNavText(ReportEventView.class, i18n.get(locale, "nav.addDisruption"));
        setNavText(ExploreEventsView.class, i18n.get(locale, "nav.allDisruptions"));
        setNavText(RewardsView.class, i18n.get(locale, "nav.rewards"));
        setNavText(FeedbackView.class, i18n.get(locale, "nav.feedback"));
        setNavText(MyContributionsView.class, i18n.get(locale, "nav.myContributions"));
        setNavText(AdminDashboardView.class, i18n.get(locale, "nav.adminDashboard"));
        setNavText(LoginView.class, i18n.get(locale, "nav.login"));
        setNavText(RegisterView.class, i18n.get(locale, "nav.register"));

        if (logoutBtn != null) {
            logoutBtn.setText(i18n.get(locale, "nav.logout"));
        }
        if (userRoleLabel != null) {
            sessionManager.getCurrentUser().ifPresent(u -> userRoleLabel.setText(i18n.translateRole(u.getRole())));
        }
    }

    private void setNavText(Class<? extends Component> target, String text) {
        Span span = navTextByTarget.get(target);
        if (span != null) {
            span.setText(text);
        }
    }

    private int safeUnreadCount(Long userId) {
        try {
            return notificationService.getUnreadCount(userId);
        } catch (Exception ex) {
            return 0;
        }
    }

    private void openNotificationsDialog(User user) {
        Locale locale = i18n.getCurrentLocale();
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(i18n.get(locale, "notif.title"));
        dialog.setWidth("480px");
        dialog.setMaxWidth("94vw");

        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);
        content.setSpacing(true);

        try {
            List<Notification> list = notificationService.getUserNotifications(user.getUserId());
            if (list.isEmpty()) {
                content.add(new Span(i18n.get(locale, "notif.empty")));
            } else {
                for (Notification n : list) {
                    Div item = new Div();
                    item.addClassName("ra-card");
                    item.getStyle().set("width", "100%").set("padding", "0.85rem");
                    if (!n.isRead()) {
                        item.getStyle().set("border-left", "4px solid var(--ra-primary)")
                                .set("background", "var(--ra-info-bg)");
                    }
                    Span msg = new Span(n.getMessage());
                    msg.getStyle().set("display", "block").set("font-size", "0.9rem")
                            .set("color", "var(--ra-text-dark)");
                    Span time = new Span(n.getCreatedAt() != null ? n.getCreatedAt().format(NOTIF_FMT) : "");
                    time.getStyle().set("font-size", "0.78rem").set("color", "var(--ra-text-muted)");
                    item.add(msg, time);
                    content.add(item);
                }
                notificationService.markAllAsRead(user.getUserId());
                if (notifBtn != null) {
                    notifBtn.setText("");
                }
            }
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "events.loadError", ex.getMessage()));
        }

        Button close = new Button(i18n.get(locale, "notif.close"), e -> dialog.close());
        close.addClassName("ra-btn-primary");
        dialog.add(content);
        dialog.getFooter().add(close);
        dialog.open();
    }

    /**
     * Reusable site footer appended at the bottom of pages with automatic instant localization.
     */
    public static Footer buildFooter() {
        return new TranslatableFooter();
    }

    private static class TranslatableFooter extends Footer implements LocaleChangeObserver {
        private final Span tagline = new Span();
        private final RouterLink aboutLink = new RouterLink("", InfoPageView.class, "about");
        private final RouterLink contactLink = new RouterLink("", InfoPageView.class, "contact");
        private final RouterLink privacyLink = new RouterLink("", InfoPageView.class, "privacy");
        private final RouterLink helpLink = new RouterLink("", InfoPageView.class, "help");

        TranslatableFooter() {
            addClassName("ra-footer");
            Div inner = new Div();
            inner.addClassName("ra-footer-inner");

            tagline.getStyle().set("font-size", "0.85rem").set("color", "var(--ra-text-muted)");

            HorizontalLayout links = new HorizontalLayout(aboutLink, contactLink, privacyLink, helpLink);
            links.getStyle().set("gap", "1.15rem").set("flex-wrap", "wrap");

            inner.add(tagline, links);
            add(inner);
            updateTexts(I18nService.resolveActiveLocale());
        }

        @Override
        public void localeChange(LocaleChangeEvent event) {
            updateTexts(event.getLocale());
        }

        private void updateTexts(Locale locale) {
            tagline.setText(I18nService.tr(locale, "footer.tagline"));
            aboutLink.setText(I18nService.tr(locale, "footer.about"));
            contactLink.setText(I18nService.tr(locale, "footer.contact"));
            privacyLink.setText(I18nService.tr(locale, "footer.privacy"));
            helpLink.setText(I18nService.tr(locale, "footer.help"));
        }
    }
}
