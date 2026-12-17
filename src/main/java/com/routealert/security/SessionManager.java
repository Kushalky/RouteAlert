package com.routealert.security;

import com.routealert.model.RouteSearchResult;
import com.routealert.model.User;
import com.vaadin.flow.server.VaadinSession;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Manages the authenticated {@link User} and transient UI/visitor state inside Vaadin's HTTP session.
 */
@Component
public class SessionManager {

    private static final String SESSION_USER_KEY = "routealert.currentUser";
    private static final String SESSION_VISITOR_TOKEN_KEY = "routealert.visitorToken";
    private static final String SESSION_PENDING_AI_ROUTE_KEY = "routealert.pendingAiRoute";
    private static final String SESSION_PENDING_AI_FOCUS_ALT_KEY = "routealert.pendingAiFocusAlt";

    public void setCurrentUser(User user) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_USER_KEY, user);
        }
    }

    public Optional<User> getCurrentUser() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Optional.empty();
        }
        Object attr = session.getAttribute(SESSION_USER_KEY);
        if (attr instanceof User user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public void updateCurrentUserPointsIfMatching(Long userId, int newPoints) {
        getCurrentUser().ifPresent(u -> {
            if (u.getUserId() != null && u.getUserId().equals(userId)) {
                u.setRewardPoints(newPoints);
            }
        });
    }

    public boolean isLoggedIn() {
        return getCurrentUser().isPresent();
    }

    public boolean isAdmin() {
        return getCurrentUser().map(User::canModerateReports).orElse(false);
    }

    public String getOrCreateVisitorToken() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return "anon-" + UUID.randomUUID();
        }
        Object existing = session.getAttribute(SESSION_VISITOR_TOKEN_KEY);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        String token = "vis-" + UUID.randomUUID();
        session.setAttribute(SESSION_VISITOR_TOKEN_KEY, token);
        return token;
    }

    public String getActorKey() {
        return getCurrentUser()
                .map(u -> "U" + u.getUserId())
                .orElseGet(this::getOrCreateVisitorToken);
    }

    public void setPendingAiRoute(RouteSearchResult result, boolean focusAlternative) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_PENDING_AI_ROUTE_KEY, result);
            session.setAttribute(SESSION_PENDING_AI_FOCUS_ALT_KEY, focusAlternative);
        }
    }

    public Optional<PendingAiMapPayload> consumePendingAiRoute() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Optional.empty();
        }
        Object routeObj = session.getAttribute(SESSION_PENDING_AI_ROUTE_KEY);
        Object altObj = session.getAttribute(SESSION_PENDING_AI_FOCUS_ALT_KEY);
        session.setAttribute(SESSION_PENDING_AI_ROUTE_KEY, null);
        session.setAttribute(SESSION_PENDING_AI_FOCUS_ALT_KEY, null);
        if (routeObj instanceof RouteSearchResult res) {
            return Optional.of(new PendingAiMapPayload(res, Boolean.TRUE.equals(altObj)));
        }
        return Optional.empty();
    }

    public void clearSession() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_USER_KEY, null);
            session.close();
        }
    }

    public record PendingAiMapPayload(RouteSearchResult routeResult, boolean focusAlternative) {
    }
}
