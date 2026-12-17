package com.routealert.security;

import com.routealert.service.I18nService;
import com.routealert.ui.views.AdminDashboardView;
import com.routealert.ui.views.HomeView;
import com.routealert.ui.views.LoginView;
import com.routealert.ui.views.MyContributionsView;
import com.routealert.ui.views.ReportEventView;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinServiceInitListener;
import com.vaadin.flow.server.VaadinSession;
import jakarta.servlet.http.Cookie;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Enforces role-based access control on protected Vaadin routes before navigation renders,
 * and restores persisted theme & language cookies on UI initialization.
 */
@Component
public class AccessControlListener implements VaadinServiceInitListener {

    private static final Set<Class<?>> AUTH_REQUIRED_VIEWS = Set.of(
            ReportEventView.class,
            MyContributionsView.class
    );

    private final SessionManager sessionManager;
    private final I18nService i18nService;

    public AccessControlListener(SessionManager sessionManager, I18nService i18nService) {
        this.sessionManager = sessionManager;
        this.i18nService = i18nService;
    }

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.getSource().addUIInitListener(uiEvent -> {
            restorePreferencesFromCookies(uiEvent.getUI());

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
            });
        });
    }

    private void restorePreferencesFromCookies(com.vaadin.flow.component.UI ui) {
        VaadinRequest req = VaadinRequest.getCurrent();
        VaadinSession session = ui.getSession();
        String cookieLang = null;
        String cookieTheme = null;

        if (req != null && req.getCookies() != null) {
            for (Cookie c : req.getCookies()) {
                if ("routealert_lang".equals(c.getName())) {
                    cookieLang = c.getValue();
                } else if ("routealert_theme".equals(c.getName())) {
                    cookieTheme = c.getValue();
                }
            }
        }

        if (session != null && session.getAttribute(I18nService.SESSION_LOCALE_KEY) == null && cookieLang != null) {
            var locale = i18nService.localeForCode(cookieLang);
            session.setAttribute(I18nService.SESSION_LOCALE_KEY, locale);
            session.setLocale(locale);
            ui.setLocale(locale);
        } else {
            ui.setLocale(i18nService.getCurrentLocale());
        }

        if (session != null && session.getAttribute(I18nService.SESSION_THEME_KEY) == null && cookieTheme != null) {
            i18nService.setCurrentTheme(cookieTheme);
        }
        String activeTheme = i18nService.getCurrentTheme();
        ui.getPage().executeJs("document.documentElement.setAttribute('data-theme', $0);", activeTheme);
    }
}
