package com.routealert.ui.components;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.service.I18nService;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;

import java.util.Locale;
import java.util.function.Function;

/**
 * Factory for styled status, category, and disruption-severity pill badges
 * supporting instant multilingual updates.
 */
public final class StatusBadge {

    private StatusBadge() {
    }

    public static Span forStatus(ReportStatus status) {
        return new LocalizedBadge(
                status != null ? status.getCssClass() : "status-expired",
                locale -> I18nService.trReportStatus(locale, status)
        );
    }

    public static Span forEventLifecycle(String label, ReportStatus status) {
        return new LocalizedBadge(
                status != null ? status.getCssClass() : "status-approved",
                locale -> I18nService.trLifecycle(locale, label)
        );
    }

    public static Span forCategory(EventType type) {
        return new LocalizedBadge(
                type != null ? type.getBadgeCssClass() : "badge-slate",
                locale -> I18nService.trEventTypeShort(locale, type)
        );
    }

    public static Span forDisruptionLevel(DisruptionLevel level) {
        return new LocalizedBadge(
                level != null ? level.getCssClass() : "level-moderate",
                locale -> I18nService.trDisruptionLevel(locale, level)
        );
    }

    private static final class LocalizedBadge extends Span implements LocaleChangeObserver {
        private final Function<Locale, String> textSupplier;

        private LocalizedBadge(String cssClass, Function<Locale, String> textSupplier) {
            this.textSupplier = textSupplier;
            addClassNames("ra-badge", cssClass);
            setText(textSupplier.apply(I18nService.resolveActiveLocale()));
        }

        @Override
        public void localeChange(LocaleChangeEvent event) {
            setText(textSupplier.apply(event.getLocale()));
        }
    }
}
