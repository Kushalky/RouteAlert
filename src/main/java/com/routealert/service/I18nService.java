package com.routealert.service;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.UserRole;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.VaadinSession;
import org.springframework.stereotype.Service;

import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Provides Java ResourceBundle-backed localization for English, Kannada, Hindi, and Tamil,
 * plus session/UI locale tracking for instant switching without page reloads.
 */
@Service
public class I18nService {

    public static final String SESSION_LOCALE_KEY = "routealert.locale";
    public static final String SESSION_THEME_KEY = "routealert.theme";
    private static final String BUNDLE_BASE_NAME = "i18n.messages";

    public static final Locale LOCALE_EN = Locale.ENGLISH;
    public static final Locale LOCALE_KN = Locale.forLanguageTag("kn");
    public static final Locale LOCALE_HI = Locale.forLanguageTag("hi");
    public static final Locale LOCALE_TA = Locale.forLanguageTag("ta");

    private static final List<String> SUPPORTED_CODES = List.of("en", "kn", "hi", "ta");

    private static final Map<String, String> LANGUAGE_LABELS = new LinkedHashMap<>();
    static {
        LANGUAGE_LABELS.put("en", "English");
        LANGUAGE_LABELS.put("kn", "ಕನ್ನಡ");
        LANGUAGE_LABELS.put("hi", "हिन्दी");
        LANGUAGE_LABELS.put("ta", "தமிழ்");
    }

    public List<String> getSupportedLanguageCodes() {
        return SUPPORTED_CODES;
    }

    public String getLanguageDisplayName(String code) {
        return LANGUAGE_LABELS.getOrDefault(normalizeCode(code), "English");
    }

    public Locale localeForCode(String code) {
        return switch (normalizeCode(code)) {
            case "kn" -> LOCALE_KN;
            case "hi" -> LOCALE_HI;
            case "ta" -> LOCALE_TA;
            default -> LOCALE_EN;
        };
    }

    public String normalizeCode(String code) {
        if (code == null) {
            return "en";
        }
        String lower = code.trim().toLowerCase(Locale.ROOT);
        if (lower.startsWith("kn")) {
            return "kn";
        }
        if (lower.startsWith("hi")) {
            return "hi";
        }
        if (lower.startsWith("ta")) {
            return "ta";
        }
        return "en";
    }

    public Locale getCurrentLocale() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            Object stored = session.getAttribute(SESSION_LOCALE_KEY);
            if (stored instanceof Locale loc) {
                return localeForCode(loc.getLanguage());
            }
        }
        UI ui = UI.getCurrent();
        if (ui != null && ui.getLocale() != null) {
            return localeForCode(ui.getLocale().getLanguage());
        }
        return LOCALE_EN;
    }

    public String getCurrentLanguageCode() {
        return normalizeCode(getCurrentLocale().getLanguage());
    }

    public void setCurrentLanguage(String code) {
        Locale target = localeForCode(code);
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_LOCALE_KEY, target);
            session.setLocale(target);
        }
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.setLocale(target);
        }
    }

    public String getCurrentTheme() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            Object stored = session.getAttribute(SESSION_THEME_KEY);
            if ("dark".equals(stored)) {
                return "dark";
            }
        }
        return "light";
    }

    public void setCurrentTheme(String theme) {
        String normalized = "dark".equalsIgnoreCase(theme) ? "dark" : "light";
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_THEME_KEY, normalized);
        }
    }

    public static String tr(String key, Object... args) {
        return tr(resolveActiveLocale(), key, args);
    }

    public static String tr(Locale locale, String key, Object... args) {
        Locale effective = locale != null ? staticLocaleForCode(locale.getLanguage()) : LOCALE_EN;
        String pattern = staticLookupPattern(effective, key);
        if (args == null || args.length == 0) {
            return pattern;
        }
        String escaped = pattern.replace("'", "''");
        return MessageFormat.format(escaped, args);
    }

    public static Locale resolveActiveLocale() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            Object stored = session.getAttribute(SESSION_LOCALE_KEY);
            if (stored instanceof Locale loc) {
                return staticLocaleForCode(loc.getLanguage());
            }
        }
        UI ui = UI.getCurrent();
        if (ui != null && ui.getLocale() != null) {
            return staticLocaleForCode(ui.getLocale().getLanguage());
        }
        return LOCALE_EN;
    }

    private static Locale staticLocaleForCode(String code) {
        if (code == null) {
            return LOCALE_EN;
        }
        String lower = code.trim().toLowerCase(Locale.ROOT);
        if (lower.startsWith("kn")) {
            return LOCALE_KN;
        }
        if (lower.startsWith("hi")) {
            return LOCALE_HI;
        }
        if (lower.startsWith("ta")) {
            return LOCALE_TA;
        }
        return LOCALE_EN;
    }

    public String get(String key, Object... args) {
        return tr(getCurrentLocale(), key, args);
    }

    public String get(Locale locale, String key, Object... args) {
        return tr(locale, key, args);
    }

    private static String staticLookupPattern(Locale locale, String key) {
        try {
            ResourceBundle bundle = ResourceBundle.getBundle(
                    BUNDLE_BASE_NAME,
                    locale,
                    ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)
            );
            if (bundle.containsKey(key)) {
                return bundle.getString(key);
            }
        } catch (MissingResourceException ignored) {
            // Fall through to English fallback bundle
        }
        try {
            ResourceBundle enBundle = ResourceBundle.getBundle(
                    BUNDLE_BASE_NAME,
                    LOCALE_EN,
                    ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)
            );
            if (enBundle.containsKey(key)) {
                return enBundle.getString(key);
            }
        } catch (MissingResourceException ignored) {
            // Return key below if completely missing
        }
        return key;
    }

    public String translateEventType(EventType type) {
        return trEventType(getCurrentLocale(), type);
    }

    public String translateEventTypeShort(EventType type) {
        return trEventTypeShort(getCurrentLocale(), type);
    }

    public String translateReportStatus(ReportStatus status) {
        return trReportStatus(getCurrentLocale(), status);
    }

    public String translateLifecycle(String lifecycleLabel) {
        return trLifecycle(getCurrentLocale(), lifecycleLabel);
    }

    public String translateDisruptionLevel(DisruptionLevel level) {
        return trDisruptionLevel(getCurrentLocale(), level);
    }

    public String translateRole(UserRole role) {
        return role == null ? get("role.CONTRIBUTOR") : get("role." + role.name());
    }

    public static String trEventType(Locale locale, EventType type) {
        return type == null ? tr(locale, "category.OTHER_DISRUPTION") : tr(locale, "category." + type.name());
    }

    public static String trEventTypeShort(Locale locale, EventType type) {
        return type == null ? tr(locale, "category.short.OTHER_DISRUPTION") : tr(locale, "category.short." + type.name());
    }

    public static String trReportStatus(Locale locale, ReportStatus status) {
        return status == null ? tr(locale, "status.UNKNOWN") : tr(locale, "status." + status.name());
    }

    public static String trLifecycle(Locale locale, String lifecycleLabel) {
        if (lifecycleLabel == null) {
            return tr(locale, "status.UNKNOWN");
        }
        return switch (lifecycleLabel.trim().toLowerCase(Locale.ROOT)) {
            case "active now" -> tr(locale, "lifecycle.ACTIVE");
            case "upcoming" -> tr(locale, "lifecycle.UPCOMING");
            case "resolved" -> tr(locale, "lifecycle.RESOLVED");
            case "pending review" -> tr(locale, "status.PENDING");
            case "rejected" -> tr(locale, "status.REJECTED");
            case "expired" -> tr(locale, "status.EXPIRED");
            default -> lifecycleLabel;
        };
    }

    public static String trDisruptionLevel(Locale locale, DisruptionLevel level) {
        return level == null ? tr(locale, "level.MODERATE") : tr(locale, "level." + level.name());
    }
}
