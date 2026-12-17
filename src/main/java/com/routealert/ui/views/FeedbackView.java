package com.routealert.ui.views;

import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.FeedbackService;
import com.routealert.service.FeedbackService.SubmissionOutcome;
import com.routealert.service.I18nService;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Feedback page allowing commuters and contributors to rate RouteAlert (1-5 stars),
 * select a feedback category, and submit suggestions saved in MySQL.
 */
@Route(value = "feedback", layout = MainLayout.class)
public class FeedbackView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private final FeedbackService feedbackService;
    private final SessionManager sessionManager;
    private final I18nService i18n;

    private final H1 title = new H1();
    private final Paragraph subtitle = new Paragraph();
    private final Span ratingLabel = new Span();
    private final Span ratingHint = new Span();
    private final List<Button> starButtons = new ArrayList<>();
    private final ComboBox<String> categorySelect = new ComboBox<>();
    private final TextArea commentArea = new TextArea();
    private final Button submitBtn = new Button("", VaadinIcon.PAPERPLANE.create());

    private int selectedRating = 5;

    public FeedbackView(FeedbackService feedbackService, SessionManager sessionManager, I18nService i18n) {
        this.feedbackService = feedbackService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div container = new Div();
        container.addClassName("ra-page-wrap");

        Div header = new Div();
        header.addClassName("ra-page-header");
        title.addClassName("ra-section-title");
        subtitle.addClassName("ra-section-subtitle");
        header.add(title, subtitle);

        Div card = new Div();
        card.addClassName("ra-card");
        card.getStyle().set("max-width", "680px");

        ratingLabel.getStyle().set("display", "block").set("font-weight", "700")
                .set("font-size", "0.92rem").set("color", "var(--ra-text-dark)")
                .set("margin-bottom", "0.45rem");

        HorizontalLayout starsRow = new HorizontalLayout();
        starsRow.setPadding(false);
        starsRow.setSpacing(false);
        starsRow.setAlignItems(FlexComponent.Alignment.CENTER);
        starsRow.getStyle().set("gap", "0.4rem").set("margin-bottom", "0.9rem").set("flex-wrap", "wrap");

        for (int s = 1; s <= 5; s++) {
            final int score = s;
            Button starBtn = new Button();
            starBtn.addClassName("ra-star-btn");
            starBtn.getElement().setAttribute("aria-label", score + " stars");
            starBtn.addClickListener(e -> {
                selectedRating = score;
                refreshStarButtons(i18n.getCurrentLocale());
            });
            starButtons.add(starBtn);
            starsRow.add(starBtn);
        }
        ratingHint.getStyle().set("margin-left", "0.5rem").set("font-size", "0.86rem")
                .set("font-weight", "600").set("color", "var(--ra-text-muted)");
        starsRow.add(ratingHint);

        categorySelect.setItems(FeedbackService.GENERAL_CATEGORIES);
        categorySelect.setValue("Website Experience");
        categorySelect.setWidthFull();
        categorySelect.setRequiredIndicatorVisible(true);
        categorySelect.getStyle().set("margin-bottom", "0.75rem");

        commentArea.setWidthFull();
        commentArea.setMinHeight("130px");
        commentArea.setRequiredIndicatorVisible(true);

        submitBtn.addClassName("ra-btn-primary");
        submitBtn.getStyle().set("margin-top", "1rem").set("padding", "0.65rem 1.5rem");
        submitBtn.addClickListener(e -> handleSubmit());

        Div rewardNote = new Div();
        rewardNote.addClassName("ra-info-box");
        rewardNote.setText(i18n.get("feedback.rewardHint"));

        card.add(ratingLabel, starsRow, categorySelect, commentArea, submitBtn, rewardNote);
        container.add(header, card, MainLayout.buildFooter());
        add(container);

        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("feedback.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        applyLocalizedTexts(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "feedback.pageTitle"));
        }
        title.setText(i18n.get(locale, "feedback.title"));
        subtitle.setText(i18n.get(locale, "feedback.subtitle"));
        ratingLabel.setText(i18n.get(locale, "feedback.ratingLabel"));
        categorySelect.setLabel(i18n.get(locale, "feedback.categoryLabel"));
        categorySelect.setItemLabelGenerator(cat -> i18n.get(locale, "feedback.cat." + normalizeCatKey(cat)));
        categorySelect.getDataProvider().refreshAll();
        commentArea.setLabel(i18n.get(locale, "feedback.commentLabel"));
        commentArea.setPlaceholder(i18n.get(locale, "feedback.commentPlaceholder"));
        submitBtn.setText(i18n.get(locale, "feedback.submitBtn"));
        refreshStarButtons(locale);
    }

    private String normalizeCatKey(String cat) {
        return switch (cat) {
            case "Website Experience" -> "website";
            case "Route Search" -> "route";
            case "AI Assistant" -> "ai";
            case "Disruption Information" -> "disruption";
            case "Suggestions" -> "suggestions";
            default -> "other";
        };
    }

    private void refreshStarButtons(Locale locale) {
        for (int i = 0; i < starButtons.size(); i++) {
            Button btn = starButtons.get(i);
            boolean active = (i + 1) <= selectedRating;
            Icon icon = active ? VaadinIcon.STAR.create() : VaadinIcon.STAR_O.create();
            icon.setSize("20px");
            btn.setIcon(icon);
            if (active) {
                btn.addClassName("active");
            } else {
                btn.removeClassName("active");
            }
        }
        ratingHint.setText(i18n.get(locale, "feedback.ratingValue", selectedRating));
    }

    private void handleSubmit() {
        Locale locale = i18n.getCurrentLocale();
        User currentUser = sessionManager.getCurrentUser().orElse(null);
        try {
            SubmissionOutcome outcome = feedbackService.submitGeneralFeedback(
                    currentUser,
                    selectedRating,
                    categorySelect.getValue(),
                    commentArea.getValue()
            );
            String msg = outcome.pointsAwarded() > 0
                    ? i18n.get(locale, "feedback.submitSuccessPoints", outcome.pointsAwarded())
                    : i18n.get(locale, "feedback.submitSuccess");
            UiAlerts.showSuccess(msg);
            commentArea.clear();
        } catch (DuplicateReportException | InvalidEventException ex) {
            UiAlerts.showError(ex.getMessage());
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "feedback.submitError", ex.getMessage()));
        }
    }
}
