package com.routealert.ui.components;

import com.routealert.model.RouteSearchResult;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.FeedbackService;
import com.routealert.service.FeedbackService.SubmissionOutcome;
import com.routealert.service.I18nService;
import com.routealert.service.RouteAlertAiService;
import com.routealert.service.RouteAlertAiService.AiChatResponse;
import com.routealert.ui.views.HomeView;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;

import java.util.List;
import java.util.Locale;

/**
 * Floating "RouteAlert AI" chat assistant accessible from every page in the bottom-right corner.
 * Supports natural-language route queries, suggested prompts, animated typing indicator,
 * original vs. alternative map handoff buttons, and Helpful / Not Helpful feedback.
 */
public class RouteAlertChatWidget extends Div implements LocaleChangeObserver {

    private final RouteAlertAiService aiService;
    private final FeedbackService feedbackService;
    private final SessionManager sessionManager;
    private final I18nService i18n;

    private final Button fabButton = new Button("", VaadinIcon.CHAT.create());
    private final Div chatWindow = new Div();
    private final Span headerTitle = new Span();
    private final Span headerBadge = new Span();
    private final Button minimizeBtn = new Button(VaadinIcon.MINUS.create());
    private final Button closeBtn = new Button(VaadinIcon.CLOSE_SMALL.create());

    private final Div messagesList = new Div();
    private final Div welcomeBubble = new Div();
    private final Div suggestionsBar = new Div();
    private final Button sug1 = new Button();
    private final Button sug2 = new Button();
    private final Button sug3 = new Button();
    private final Button sug4 = new Button();

    private final Div typingIndicator = new Div();
    private final TextField inputField = new TextField();
    private final Button sendBtn = new Button(VaadinIcon.PAPERPLANE.create());

    private RouteSearchResult lastRouteResult;

    public RouteAlertChatWidget(RouteAlertAiService aiService,
                                FeedbackService feedbackService,
                                SessionManager sessionManager,
                                I18nService i18n) {
        this.aiService = aiService;
        this.feedbackService = feedbackService;
        this.sessionManager = sessionManager;
        this.i18n = i18n;

        addClassName("ra-ai-widget-root");
        buildFab();
        buildChatWindow();

        add(chatWindow, fabButton);
        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        applyLocalizedTexts(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void buildFab() {
        fabButton.addClassName("ra-ai-fab");
        fabButton.addClickListener(e -> openWindow());
    }

    private void buildChatWindow() {
        chatWindow.addClassName("ra-ai-window");
        chatWindow.setVisible(false);

        // Header
        HorizontalLayout header = new HorizontalLayout();
        header.addClassName("ra-ai-header");
        header.setWidthFull();
        header.setPadding(false);
        header.setSpacing(false);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setAlignItems(FlexComponent.Alignment.CENTER);

        HorizontalLayout titleGroup = new HorizontalLayout();
        titleGroup.setPadding(false);
        titleGroup.setSpacing(false);
        titleGroup.setAlignItems(FlexComponent.Alignment.CENTER);
        titleGroup.getStyle().set("gap", "8px");

        Span botIcon = new Span(VaadinIcon.AUTOMATION.create());
        botIcon.addClassName("ra-ai-avatar");
        headerTitle.getStyle().set("font-weight", "800").set("font-size", "0.95rem").set("color", "#FFFFFF");
        headerBadge.addClassName("ra-ai-status-pill");
        titleGroup.add(botIcon, headerTitle, headerBadge);

        HorizontalLayout windowControls = new HorizontalLayout(minimizeBtn, closeBtn);
        windowControls.setPadding(false);
        windowControls.setSpacing(false);
        windowControls.getStyle().set("gap", "4px");
        minimizeBtn.addClassName("ra-ai-ctrl-btn");
        closeBtn.addClassName("ra-ai-ctrl-btn");
        minimizeBtn.addClickListener(e -> minimizeWindow());
        closeBtn.addClickListener(e -> closeAndResetWindow());

        header.add(titleGroup, windowControls);

        // Messages + Welcome + Suggested Prompts
        messagesList.addClassName("ra-ai-messages");

        welcomeBubble.addClassNames("ra-ai-bubble", "ra-ai-bubble-assistant");

        suggestionsBar.addClassName("ra-ai-suggestions");
        for (Button chip : List.of(sug1, sug2, sug3, sug4)) {
            chip.addClassName("ra-ai-suggestion-chip");
            chip.addClickListener(e -> submitQuestion(chip.getText()));
            suggestionsBar.add(chip);
        }

        typingIndicator.addClassName("ra-ai-typing");
        typingIndicator.setVisible(false);
        typingIndicator.add(new Span(), new Span(), new Span());

        messagesList.add(welcomeBubble, suggestionsBar, typingIndicator);

        // Input Row
        HorizontalLayout inputRow = new HorizontalLayout();
        inputRow.addClassName("ra-ai-input-row");
        inputRow.setWidthFull();
        inputRow.setPadding(false);
        inputRow.setSpacing(false);
        inputRow.setAlignItems(FlexComponent.Alignment.CENTER);
        inputRow.getStyle().set("gap", "6px");

        inputField.setWidthFull();
        inputField.setClearButtonVisible(true);
        inputField.addKeyPressListener(Key.ENTER, e -> submitQuestion(inputField.getValue()));

        sendBtn.addClassName("ra-btn-primary");
        sendBtn.getStyle().set("min-width", "40px").set("height", "38px").set("padding", "0");
        sendBtn.addClickListener(e -> submitQuestion(inputField.getValue()));

        inputRow.add(inputField, sendBtn);
        inputRow.setFlexGrow(1, inputField);

        chatWindow.add(header, messagesList, inputRow);
    }

    private void openWindow() {
        chatWindow.setVisible(true);
        fabButton.setVisible(false);
        scrollMessagesToBottom();
    }

    private void minimizeWindow() {
        chatWindow.setVisible(false);
        fabButton.setVisible(true);
    }

    private void closeAndResetWindow() {
        chatWindow.setVisible(false);
        fabButton.setVisible(true);
    }

    private void submitQuestion(String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) {
            return;
        }
        inputField.clear();

        Div userBubble = new Div();
        userBubble.addClassNames("ra-ai-bubble", "ra-ai-bubble-user");
        userBubble.setText(text);
        messagesList.addComponentAtIndex(messagesList.indexOf(typingIndicator), userBubble);

        typingIndicator.setVisible(true);
        scrollMessagesToBottom();

        // Short client-side timer paints typing indicator immediately before running backend route + AI lookup
        getElement().executeJs("setTimeout(() => { $0.$server.processAiQuery($1); }, 60);", getElement(), text);
    }

    @ClientCallable
    public void processAiQuery(String question) {
        Locale locale = i18n.getCurrentLocale();
        AiChatResponse response = aiService.askAssistant(question, lastRouteResult, locale);
        if (response.routeResult() != null) {
            lastRouteResult = response.routeResult();
        }

        typingIndicator.setVisible(false);
        appendAssistantBubble(question, response, locale);
        scrollMessagesToBottom();
    }

    private void appendAssistantBubble(String question, AiChatResponse response, Locale locale) {
        Div wrapper = new Div();
        wrapper.addClassName("ra-ai-response-group");

        Div bubble = new Div();
        bubble.addClassNames("ra-ai-bubble", "ra-ai-bubble-assistant");
        bubble.getStyle().set("white-space", "pre-line");
        bubble.setText(response.replyText());
        wrapper.add(bubble);

        // Route Map & Alternative Actions when a route was evaluated
        RouteSearchResult res = response.routeResult();
        if (res != null && res.getStatus() != RouteSearchResult.Status.UNABLE_TO_DETERMINE_ROUTE) {
            Div routeActions = new Div();
            routeActions.addClassName("ra-ai-action-row");

            if (res.hasAlternativeRoute()) {
                Button viewAltBtn = new Button(i18n.get(locale, "ai.btn.viewAlt"), VaadinIcon.SPLIT.create());
                viewAltBtn.addClassName("ra-ai-action-btn");
                viewAltBtn.addClickListener(e -> openRouteOnMap(res, true));
                routeActions.add(viewAltBtn);
            }

            Button showMapBtn = new Button(i18n.get(locale, "ai.btn.showMap"), VaadinIcon.MAP_MARKER.create());
            showMapBtn.addClassName("ra-ai-action-btn");
            showMapBtn.addClickListener(e -> openRouteOnMap(res, false));

            Button anotherBtn = new Button(i18n.get(locale, "ai.btn.checkAnother"), VaadinIcon.REFRESH.create());
            anotherBtn.addClassName("ra-ai-action-btn");
            anotherBtn.addClickListener(e -> {
                inputField.clear();
                inputField.focus();
            });

            routeActions.add(showMapBtn, anotherBtn);
            wrapper.add(routeActions);
        }

        // Helpful / Not Helpful Feedback Row
        Div feedbackRow = new Div();
        feedbackRow.addClassName("ra-ai-feedback-row");

        Button helpfulBtn = new Button(i18n.get(locale, "ai.feedback.helpful"), VaadinIcon.THUMBS_UP.create());
        Button notHelpfulBtn = new Button(i18n.get(locale, "ai.feedback.notHelpful"), VaadinIcon.THUMBS_DOWN.create());
        helpfulBtn.addClassName("ra-ai-feedback-btn");
        notHelpfulBtn.addClassName("ra-ai-feedback-btn");

        helpfulBtn.addClickListener(e -> submitAiRating(feedbackRow, response.responseId(), question, true, locale));
        notHelpfulBtn.addClickListener(e -> submitAiRating(feedbackRow, response.responseId(), question, false, locale));

        feedbackRow.add(helpfulBtn, notHelpfulBtn);
        wrapper.add(feedbackRow);

        messagesList.addComponentAtIndex(messagesList.indexOf(typingIndicator), wrapper);
    }

    private void submitAiRating(Div feedbackRow, String responseId, String question, boolean helpful, Locale locale) {
        try {
            User user = sessionManager.getCurrentUser().orElse(null);
            SubmissionOutcome outcome = feedbackService.submitAiFeedback(user, responseId, question, helpful);
            feedbackRow.removeAll();
            Span badge = new Span(outcome.pointsAwarded() > 0
                    ? i18n.get(locale, "ai.feedback.savedPoints", outcome.pointsAwarded())
                    : i18n.get(locale, "ai.feedback.saved"));
            badge.addClassNames("ra-badge", "status-approved");
            feedbackRow.add(badge);
        } catch (Exception ex) {
            UiAlerts.showError(ex.getMessage());
        }
    }

    private void openRouteOnMap(RouteSearchResult res, boolean focusAlt) {
        sessionManager.setPendingAiRoute(res, focusAlt);
        UI.getCurrent().getPage().setLocation("/");
    }

    private void scrollMessagesToBottom() {
        messagesList.getElement().executeJs("this.scrollTop = this.scrollHeight;");
    }

    private void applyLocalizedTexts(Locale locale) {
        fabButton.setText(i18n.get(locale, "ai.fabLabel"));
        headerTitle.setText(i18n.get(locale, "ai.title"));
        headerBadge.setText(i18n.get(locale, "ai.badge"));
        minimizeBtn.getElement().setAttribute("title", i18n.get(locale, "ai.minimize"));
        closeBtn.getElement().setAttribute("title", i18n.get(locale, "ai.close"));
        welcomeBubble.setText(i18n.get(locale, "ai.welcome"));
        sug1.setText(i18n.get(locale, "ai.sug1"));
        sug2.setText(i18n.get(locale, "ai.sug2"));
        sug3.setText(i18n.get(locale, "ai.sug3"));
        sug4.setText(i18n.get(locale, "ai.sug4"));
        inputField.setPlaceholder(i18n.get(locale, "ai.inputPlaceholder"));
        sendBtn.getElement().setAttribute("title", i18n.get(locale, "ai.send"));
    }
}
