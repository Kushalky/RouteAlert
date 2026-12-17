package com.routealert.ui.views;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.InvalidLocationException;
import com.routealert.model.Report;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import com.routealert.service.I18nService;
import com.routealert.service.ReportService;
import com.routealert.ui.components.LeafletMapComponent;
import com.routealert.ui.components.UiAlerts;
import com.routealert.ui.layout.MainLayout;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.component.upload.receivers.MemoryBuffer;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Authenticated form allowing community members to report a road disruption or public event.
 * Supports instant multilingual updates and Light/Dark theme variables.
 */
@Route(value = "report", layout = MainLayout.class)
public class ReportEventView extends VerticalLayout implements LocaleChangeObserver, HasDynamicTitle {

    private final ReportService reportService;
    private final SessionManager sessionManager;
    private final I18nService i18n;

    private final H1 title = new H1();
    private final Paragraph sub = new Paragraph();
    private final TextField titleField = new TextField();
    private final ComboBox<EventType> categoryField = new ComboBox<>();
    private final TextArea descriptionField = new TextArea();
    private final TextField locationField = new TextField();
    private final TextField roadField = new TextField();
    private final NumberField latitudeField = new NumberField();
    private final NumberField longitudeField = new NumberField();
    private final DateTimePicker startTimeField = new DateTimePicker();
    private final DateTimePicker endTimeField = new DateTimePicker();
    private final ComboBox<DisruptionLevel> levelField = new ComboBox<>();
    private final TextField altRouteField = new TextField();
    private final TextArea altDescField = new TextArea();

    private final H3 pickerTitle = new H3();
    private final H3 uploadTitle = new H3();
    private final Span uploadStatus = new Span();
    private final Button submitBtn = new Button("", VaadinIcon.CHECK_CIRCLE.create());
    private final Button clearBtn = new Button();

    private String uploadedFileName;
    private byte[] uploadedBytes;

    public ReportEventView(ReportService reportService, SessionManager sessionManager, I18nService i18n) {
        this.reportService = reportService;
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
        sub.addClassName("ra-section-subtitle");
        header.add(title, sub);

        Div formCard = new Div();
        formCard.addClassName("ra-card");

        configureFields();

        FormLayout form = new FormLayout();
        form.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("680px", 2)
        );
        form.add(
                titleField, categoryField,
                locationField, roadField,
                latitudeField, longitudeField,
                startTimeField, endTimeField,
                levelField, altRouteField
        );
        form.setColspan(descriptionField, 2);
        form.setColspan(altDescField, 2);
        form.add(descriptionField, altDescField);

        pickerTitle.getStyle().set("margin", "1.25rem 0 0.5rem 0").set("font-size", "1rem").set("color", "var(--ra-text-dark)");
        LeafletMapComponent pickerMap = new LeafletMapComponent(12.9716, 77.5946, 12, true);
        pickerMap.setCoordinatePickListener((lat, lng) -> {
            latitudeField.setValue(lat);
            longitudeField.setValue(lng);
            UiAlerts.showInfo(i18n.get("report.picker.pinned", lat, lng));
        });

        uploadTitle.getStyle().set("margin", "1.25rem 0 0.5rem 0").set("font-size", "1rem").set("color", "var(--ra-text-dark)");
        MemoryBuffer buffer = new MemoryBuffer();
        Upload upload = new Upload(buffer);
        upload.setMaxFiles(1);
        upload.setMaxFileSize(5 * 1024 * 1024);
        upload.setAcceptedFileTypes("image/png", "image/jpeg", "image/webp");
        uploadStatus.getStyle().set("font-size", "0.84rem").set("color", "var(--ra-text-muted)");

        upload.addSucceededListener(event -> {
            try {
                uploadedFileName = event.getFileName();
                uploadedBytes = buffer.getInputStream().readAllBytes();
                uploadStatus.setText(i18n.get("report.upload.attached", uploadedFileName));
            } catch (IOException ex) {
                UiAlerts.showError(i18n.get("report.upload.readError"));
            }
        });
        upload.addFileRejectedListener(event -> UiAlerts.showError(event.getErrorMessage()));

        submitBtn.addClassName("ra-btn-primary");
        submitBtn.getStyle().set("padding", "0.75rem 1.75rem").set("font-size", "1rem");
        submitBtn.addClickListener(e -> handleSubmit());

        clearBtn.addClassName("ra-btn-secondary");
        clearBtn.addClickListener(e -> resetForm());

        HorizontalLayout actions = new HorizontalLayout(submitBtn, clearBtn);
        actions.getStyle().set("margin-top", "1.5rem").set("gap", "0.75rem").set("flex-wrap", "wrap");

        formCard.add(form, pickerTitle, pickerMap, uploadTitle, upload, uploadStatus, actions);
        container.add(header, formCard);
        add(container, MainLayout.buildFooter());

        applyLocalizedTexts(i18n.getCurrentLocale());
    }

    @Override
    public String getPageTitle() {
        return i18n.get("report.pageTitle");
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        applyLocalizedTexts(i18n.localeForCode(event.getLocale().getLanguage()));
    }

    private void configureFields() {
        titleField.setRequiredIndicatorVisible(true);

        categoryField.setItems(EventType.values());
        categoryField.setRequiredIndicatorVisible(true);

        descriptionField.setRequiredIndicatorVisible(true);
        descriptionField.setMinHeight("110px");

        locationField.setRequiredIndicatorVisible(true);
        roadField.setRequiredIndicatorVisible(true);

        latitudeField.setRequiredIndicatorVisible(true);
        latitudeField.setValue(12.9716);
        latitudeField.setStep(0.0001);

        longitudeField.setRequiredIndicatorVisible(true);
        longitudeField.setValue(77.5946);
        longitudeField.setStep(0.0001);

        startTimeField.setRequiredIndicatorVisible(true);
        startTimeField.setValue(LocalDateTime.now().withSecond(0).withNano(0));

        endTimeField.setRequiredIndicatorVisible(true);
        endTimeField.setValue(LocalDateTime.now().plusHours(4).withSecond(0).withNano(0));

        levelField.setItems(DisruptionLevel.values());
        levelField.setValue(DisruptionLevel.MODERATE);
        levelField.setRequiredIndicatorVisible(true);

        altDescField.setMinHeight("85px");
    }

    private void applyLocalizedTexts(Locale locale) {
        UI ui = UI.getCurrent();
        if (ui != null) {
            ui.getPage().setTitle(i18n.get(locale, "report.pageTitle"));
        }

        title.setText(i18n.get(locale, "report.title"));
        sub.setText(i18n.get(locale, "report.subtitle"));

        titleField.setLabel(i18n.get(locale, "report.field.title"));
        titleField.setPlaceholder(i18n.get(locale, "report.field.titlePlaceholder"));

        categoryField.setLabel(i18n.get(locale, "report.field.category"));
        categoryField.setItemLabelGenerator(type -> I18nService.trEventType(locale, type));
        categoryField.getDataProvider().refreshAll();

        descriptionField.setLabel(i18n.get(locale, "report.field.description"));
        descriptionField.setPlaceholder(i18n.get(locale, "report.field.descriptionPlaceholder"));

        locationField.setLabel(i18n.get(locale, "report.field.location"));
        locationField.setPlaceholder(i18n.get(locale, "report.field.locationPlaceholder"));

        roadField.setLabel(i18n.get(locale, "report.field.road"));
        roadField.setPlaceholder(i18n.get(locale, "report.field.roadPlaceholder"));

        latitudeField.setLabel(i18n.get(locale, "report.field.latitude"));
        longitudeField.setLabel(i18n.get(locale, "report.field.longitude"));
        startTimeField.setLabel(i18n.get(locale, "report.field.startTime"));
        endTimeField.setLabel(i18n.get(locale, "report.field.endTime"));

        levelField.setLabel(i18n.get(locale, "report.field.level"));
        levelField.setItemLabelGenerator(level -> I18nService.trDisruptionLevel(locale, level));
        levelField.getDataProvider().refreshAll();

        altRouteField.setLabel(i18n.get(locale, "report.field.altRoute"));
        altRouteField.setPlaceholder(i18n.get(locale, "report.field.altRoutePlaceholder"));
        altDescField.setLabel(i18n.get(locale, "report.field.altDesc"));
        altDescField.setPlaceholder(i18n.get(locale, "report.field.altDescPlaceholder"));

        pickerTitle.setText(i18n.get(locale, "report.picker.title"));
        uploadTitle.setText(i18n.get(locale, "report.upload.title"));
        if (uploadedFileName != null) {
            uploadStatus.setText(i18n.get(locale, "report.upload.attached", uploadedFileName));
        } else {
            uploadStatus.setText(i18n.get(locale, "report.upload.accepted"));
        }

        submitBtn.setText(i18n.get(locale, "report.submitBtn"));
        clearBtn.setText(i18n.get(locale, "report.resetBtn"));
    }

    private void handleSubmit() {
        User currentUser = sessionManager.getCurrentUser().orElse(null);
        if (currentUser == null) {
            UI.getCurrent().navigate(LoginView.class);
            return;
        }

        Locale locale = i18n.getCurrentLocale();
        try {
            Report created = reportService.submitReport(
                    currentUser,
                    titleField.getValue(),
                    categoryField.getValue(),
                    descriptionField.getValue(),
                    locationField.getValue(),
                    roadField.getValue(),
                    latitudeField.getValue(),
                    longitudeField.getValue(),
                    startTimeField.getValue(),
                    endTimeField.getValue(),
                    levelField.getValue(),
                    altRouteField.getValue(),
                    altDescField.getValue(),
                    uploadedFileName,
                    uploadedBytes
            );
            UiAlerts.showSuccess(i18n.get(locale, "report.submitSuccess", created.getReportId()));
            UI.getCurrent().navigate(MyContributionsView.class);
        } catch (DuplicateReportException | InvalidLocationException | InvalidEventException ex) {
            UiAlerts.showError(ex.getMessage());
        } catch (Exception ex) {
            UiAlerts.showError(i18n.get(locale, "report.submitError", ex.getMessage()));
        }
    }

    private void resetForm() {
        titleField.clear();
        categoryField.clear();
        descriptionField.clear();
        locationField.clear();
        roadField.clear();
        altRouteField.clear();
        altDescField.clear();
        uploadedFileName = null;
        uploadedBytes = null;
        uploadStatus.setText(i18n.get("report.upload.accepted"));
    }
}
