package com.routealert.ui.layout;

import com.routealert.model.Notification;
import com.routealert.model.User;
import com.routealert.security.AuthService;
import com.routealert.security.SessionManager;
import com.routealert.service.NotificationService;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.views.AdminDashboardView;
import com.routealert.ui.views.ExploreEventsView;
import com.routealert.ui.views.HomeView;
import com.routealert.ui.views.InfoPageView;
import com.routealert.ui.views.LoginView;
import com.routealert.ui.views.MyContributionsView;
import com.routealert.ui.views.RegisterView;
import com.routealert.ui.views.ReportEventView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.JavaScript;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Footer;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Hr;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.router.RouterLink;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Main application shell structured with a fixed top navy header, a HorizontalLayout
 * body containing a 280px VerticalLayout left sidebar, and a flexible main content area.
 * Implements {@link RouterLayout} directly to avoid Vaadin AppLayout shadow-DOM conflicts.
 */
@StyleSheet("https://unpkg.com/leaflet@1.9.4/dist/leaflet.css")
@StyleSheet("context://styles/main.css")
@JavaScript("https://unpkg.com/leaflet@1.9.4/dist/leaflet.js")
@JavaScript("context://scripts/map.js")
public class MainLayout extends VerticalLayout implements RouterLayout, AfterNavigationObserver {

    private static final DateTimeFormatter NOTIF_FMT = DateTimeFormatter.ofPattern("dd MMM, HH:mm");

    private final SessionManager sessionManager;
    private final AuthService authService;
    private final NotificationService notificationService;

    private final VerticalLayout sidebar = new VerticalLayout();
    private final Div backdrop = new Div();
    private final Div mainContent = new Div();
    private final Map<Class<? extends Component>, RouterLink> navLinksByTarget = new LinkedHashMap<>();
    private boolean drawerOpen = false;

    public MainLayout(SessionManager sessionManager,
                      AuthService authService,
                      NotificationService notificationService) {
        this.sessionManager = sessionManager;
        this.authService = authService;
        this.notificationService = notificationService;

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

        add(topHeader, backdrop, shellBody);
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
        Class<?> activeTarget = event.getLocationChangeEvent() != null
                ? null : null;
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
        rightGroup.getStyle().set("gap", "0.65rem");

        Span communityBadge = new Span("Community powered");
        communityBadge.addClassName("ra-community-pill");
        rightGroup.add(communityBadge);

        Optional<User> currentUser = sessionManager.getCurrentUser();
        if (currentUser.isPresent()) {
            User user = currentUser.get();
            int unread = safeUnreadCount(user.getUserId());
            Button notifBtn = new Button(unread > 0 ? String.valueOf(unread) : "", VaadinIcon.BELL.create());
            notifBtn.addClassName("ra-btn-outline-light");
            notifBtn.getElement().setAttribute("title", "Notifications");
            notifBtn.addClickListener(e -> openNotificationsDialog(user));
            rightGroup.add(notifBtn);
        }

        header.add(leftGroup, rightGroup);
        return header;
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
                sidebarLink("Home", VaadinIcon.HOME, HomeView.class),
                sidebarLink("Add Disruption", VaadinIcon.PLUS_CIRCLE, ReportEventView.class),
                sidebarLink("All Disruptions", VaadinIcon.ROAD, ExploreEventsView.class)
        );

        Hr divider = new Hr();
        divider.addClassName("ra-sidebar-divider");

        VerticalLayout accountSection = new VerticalLayout();
        accountSection.addClassName("ra-sidebar-section");
        accountSection.setPadding(false);
        accountSection.setSpacing(false);
        accountSection.setWidthFull();

        Span accountLabel = new Span("ACCOUNT");
        accountLabel.addClassName("ra-sidebar-heading");
        accountSection.add(accountLabel);

        Optional<User> currentUser = sessionManager.getCurrentUser();
        if (currentUser.isPresent()) {
            User user = currentUser.get();
            Div userCard = new Div();
            userCard.addClassName("ra-sidebar-user-card");
            Span name = new Span(user.getFullName());
            name.getStyle().set("display", "block").set("font-weight", "700")
                    .set("color", "#172B45").set("font-size", "0.9rem");
            Span role = new Span(user.getRole().getDisplayName());
            role.getStyle().set("display", "block").set("font-size", "0.76rem").set("color", "#64748b");
            userCard.add(name, role);
            accountSection.add(userCard);

            accountSection.add(sidebarLink("My Contributions", VaadinIcon.LIST, MyContributionsView.class));
            if (user.canModerateReports()) {
                accountSection.add(sidebarLink("Admin Dashboard", VaadinIcon.SHIELD, AdminDashboardView.class));
            }

            Button logoutBtn = new Button("Logout", VaadinIcon.SIGN_OUT.create());
            logoutBtn.addClassName("ra-sidebar-logout-btn");
            logoutBtn.setWidthFull();
            logoutBtn.addClickListener(e -> {
                authService.logout();
                UI.getCurrent().getPage().setLocation("/");
            });
            accountSection.add(logoutBtn);
        } else {
            accountSection.add(
                    sidebarLink("Login", VaadinIcon.SIGN_IN, LoginView.class),
                    sidebarLink("Register", VaadinIcon.USER, RegisterView.class)
            );
        }

        sidebar.add(primaryNav, divider, accountSection);
    }

    private RouterLink sidebarLink(String label, VaadinIcon iconType, Class<? extends Component> target) {
        RouterLink link = new RouterLink(target);
        link.addClassName("ra-sidebar-link");
        Icon icon = iconType.create();
        icon.setSize("18px");
        icon.addClassName("ra-sidebar-icon");
        Span text = new Span(label);
        link.add(icon, text);
        navLinksByTarget.put(target, link);
        return link;
    }

    private int safeUnreadCount(Long userId) {
        try {
            return notificationService.getUnreadCount(userId);
        } catch (Exception ex) {
            return 0;
        }
    }

    private void openNotificationsDialog(User user) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Notifications");
        dialog.setWidth("480px");
        dialog.setMaxWidth("94vw");

        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);
        content.setSpacing(true);

        try {
            List<Notification> list = notificationService.getUserNotifications(user.getUserId());
            if (list.isEmpty()) {
                content.add(new Span("You have no notifications yet."));
            } else {
                for (Notification n : list) {
                    Div item = new Div();
                    item.addClassName("ra-card");
                    item.getStyle().set("width", "100%").set("padding", "0.85rem");
                    if (!n.isRead()) {
                        item.getStyle().set("border-left", "4px solid #2450E8").set("background", "#eff6ff");
                    }
                    Span msg = new Span(n.getMessage());
                    msg.getStyle().set("display", "block").set("font-size", "0.9rem").set("color", "#0f172a");
                    Span time = new Span(n.getCreatedAt() != null ? n.getCreatedAt().format(NOTIF_FMT) : "");
                    time.getStyle().set("font-size", "0.78rem").set("color", "#64748b");
                    item.add(msg, time);
                    content.add(item);
                }
                notificationService.markAllAsRead(user.getUserId());
            }
        } catch (Exception ex) {
            UiAlerts.showError("Unable to load notifications.");
        }

        Button close = new Button("Close", e -> dialog.close());
        close.addClassName("ra-btn-primary");
        dialog.add(content);
        dialog.getFooter().add(close);
        dialog.open();
    }

    /**
     * Reusable site footer appended at the bottom of pages.
     */
    public static Footer buildFooter() {
        Footer footer = new Footer();
        footer.addClassName("ra-footer");

        Div inner = new Div();
        inner.addClassName("ra-footer-inner");

        Span tagline = new Span("RouteAlert — One person's report can save hundreds of people from an unexpected road disruption.");
        tagline.getStyle().set("font-size", "0.85rem").set("color", "#64748b");

        HorizontalLayout links = new HorizontalLayout();
        links.getStyle().set("gap", "1.15rem").set("flex-wrap", "wrap");
        links.add(
                new RouterLink("About", InfoPageView.class, "about"),
                new RouterLink("Contact", InfoPageView.class, "contact"),
                new RouterLink("Privacy Policy", InfoPageView.class, "privacy"),
                new RouterLink("Help", InfoPageView.class, "help")
        );

        inner.add(tagline, links);
        footer.add(inner);
        return footer;
    }
}
