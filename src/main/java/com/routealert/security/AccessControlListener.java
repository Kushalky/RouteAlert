package com.routealert.security;

import com.routealert.ui.views.AdminDashboardView;
import com.routealert.ui.views.HomeView;
import com.routealert.ui.views.LoginView;
import com.routealert.ui.views.MyContributionsView;
import com.routealert.ui.views.ReportEventView;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Enforces role-based access control on protected Vaadin routes before navigation renders.
 * Public views (Home, Live Map, Explore Events, Event Details, Login, Register, Info) remain open.
 */
@Component
public class AccessControlListener implements VaadinServiceInitListener {

    private static final Set<Class<?>> AUTH_REQUIRED_VIEWS = Set.of(
            ReportEventView.class,
            MyContributionsView.class
    );

    private final SessionManager sessionManager;

    public AccessControlListener(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(uiEvent ->
                uiEvent.getUI().addBeforeEnterListener(beforeEnter -> {
                    Class<?> target = beforeEnter.getNavigationTarget();

                    if (AdminDashboardView.class.equals(target)) {
                        if (!sessionManager.isLoggedIn()) {
                            beforeEnter.rerouteTo(LoginView.class);
                        } else if (!sessionManager.isAdmin()) {
                            beforeEnter.rerouteTo(HomeView.class);
                        }
                        return;
                    }

                    if (AUTH_REQUIRED_VIEWS.contains(target) && !sessionManager.isLoggedIn()) {
                        beforeEnter.rerouteTo(LoginView.class);
                    }
                })
        );
    }
}
