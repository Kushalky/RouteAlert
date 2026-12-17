package com.routealert.ui.views;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.InvalidLocationException;
import com.routealert.model.Report;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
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
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Authenticated form allowing community members to report a road disruption or public event.
 * Submitted reports enter PENDING status and require admin approval before public display.
 */
@Route(value = "report", layout = MainLayout.class)
@PageTitle("Add Disruption – RouteAlert")
public class ReportEventView extends VerticalLayout {

    private final ReportService reportService;
    private final SessionManager sessionManager;

    private final TextField titleField = new TextField("Event / Disruption Title");
    private final ComboBox<EventType> categoryField = new ComboBox<>("Event Category");
    private final TextArea descriptionField = new TextArea("Detailed Description");
    private final TextField locationField = new TextField("Location / Area Name");
    private final TextField roadField = new TextField("Affected Road Name");
    private final NumberField latitudeField = new NumberField("Latitude");
    private final NumberField longitudeField = new NumberField("Longitude");
    private final DateTimePicker startTimeField = new DateTimePicker("Start Date & Time");
    private final DateTimePicker endTimeField = new DateTimePicker("Expected End Date & Time");
    private final ComboBox<DisruptionLevel> levelField = new ComboBox<>("Expected Disruption Level");
    private final TextField altRouteField = new TextField("Suggested Alternative Road (Optional)");
    private final TextArea altDescField = new TextArea("Alternative Route Instructions (Optional)");

    private String uploadedFileName;
    private byte[] uploadedBytes;

    public ReportEventView(ReportService reportService, SessionManager sessionManager) {
        this.reportService = reportService;
        this.sessionManager = sessionManager;

        setPadding(false);
        setSpacing(false);
        setWidthFull();

        Div container = new Div();
        container.addClassName("ra-page-wrap");

        Div header = new Div();
        header.addClassName("ra-page-header");
        H1 title = new H1("Add Disruption");
        title.addClassName("ra-section-title");
        Paragraph sub = new Paragraph(
                "Submit a road closure, festival, rally, or hazard. Reports enter PENDING status until verified by an admin."
        );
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

        // Interactive Map Picker
        H3 pickerTitle = new H3("Click on the Map to Pin Exact Coordinates (Optional)");
        pickerTitle.getStyle().set("margin", "1.25rem 0 0.5rem 0").set("font-size", "1rem").set("color", "#0f172a");
        LeafletMapComponent pickerMap = new LeafletMapComponent(12.9716, 77.5946, 12, true);
        pickerMap.setCoordinatePickListener((lat, lng) -> {
            latitudeField.setValue(lat);
            longitudeField.setValue(lng);
            UiAlerts.showInfo("Pinned coordinates: " + lat + ", " + lng);
        });

        // Optional Image Upload
        H3 uploadTitle = new H3("Upload Photo Evidence (Optional, Max 5 MB)");
        uploadTitle.getStyle().set("margin", "1.25rem 0 0.5rem 0").set("font-size", "1rem").set("color", "#0f172a");
        MemoryBuffer buffer = new MemoryBuffer();
        Upload upload = new Upload(buffer);
        upload.setMaxFiles(1);
        upload.setMaxFileSize(5 * 1024 * 1024);
        upload.setAcceptedFileTypes("image/png", "image/jpeg", "image/webp");
        Span uploadStatus = new Span("Accepted formats: PNG, JPG, JPEG, WEBP");
        uploadStatus.getStyle().set("font-size", "0.84rem").set("color", "#64748b");

        upload.addSucceededListener(event -> {
            try {
                uploadedFileName = event.getFileName();
                uploadedBytes = buffer.getInputStream().readAllBytes();
                uploadStatus.setText("Attached image: " + uploadedFileName);
            } catch (IOException ex) {
                UiAlerts.showError("Failed to read uploaded file.");
            }
        });
        upload.addFileRejectedListener(event -> UiAlerts.showError(event.getErrorMessage()));

        Button submitBtn = new Button("Submit Report", VaadinIcon.CHECK_CIRCLE.create());
        submitBtn.addClassName("ra-btn-primary");
        submitBtn.getStyle().set("padding", "0.75rem 1.75rem").set("font-size", "1rem");
        submitBtn.addClickListener(e -> handleSubmit());

        Button clearBtn = new Button("Reset Form", e -> resetForm());

        HorizontalLayout actions = new HorizontalLayout(submitBtn, clearBtn);
        actions.getStyle().set("margin-top", "1.5rem").set("gap", "0.75rem").set("flex-wrap", "wrap");

        formCard.add(form, pickerTitle, pickerMap, uploadTitle, upload, uploadStatus, actions);
        container.add(header, formCard);
        add(container, MainLayout.buildFooter());
    }

    private void configureFields() {
        titleField.setRequiredIndicatorVisible(true);
        titleField.setPlaceholder("e.g., Temple Procession on Sampige Road");

        categoryField.setItems(EventType.values());
        categoryField.setItemLabelGenerator(EventType::getDisplayName);
        categoryField.setRequiredIndicatorVisible(true);

        descriptionField.setRequiredIndicatorVisible(true);
        descriptionField.setMinHeight("110px");
        descriptionField.setPlaceholder("Describe lane closures, crowd movement, police diversions, or hazards...");

        locationField.setRequiredIndicatorVisible(true);
        locationField.setPlaceholder("e.g., Malleshwaram 8th Cross, Bengaluru");

        roadField.setRequiredIndicatorVisible(true);
        roadField.setPlaceholder("e.g., Sampige Road");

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
        levelField.setItemLabelGenerator(DisruptionLevel::getDisplayName);
        levelField.setValue(DisruptionLevel.MODERATE);
        levelField.setRequiredIndicatorVisible(true);

        altRouteField.setPlaceholder("e.g., Margosa Road via 18th Cross");
        altDescField.setPlaceholder("Provide helpful detour turns or vehicle restrictions...");
        altDescField.setMinHeight("85px");
    }

    private void handleSubmit() {
        User currentUser = sessionManager.getCurrentUser().orElse(null);
        if (currentUser == null) {
            UI.getCurrent().navigate(LoginView.class);
            return;
        }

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
            UiAlerts.showSuccess("Report #" + created.getReportId()
                    + " submitted successfully! Status is PENDING admin verification.");
            UI.getCurrent().navigate(MyContributionsView.class);
        } catch (DuplicateReportException | InvalidLocationException | InvalidEventException ex) {
            UiAlerts.showError(ex.getMessage());
        } catch (Exception ex) {
            UiAlerts.showError("Unable to submit report right now: " + ex.getMessage());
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
    }
}
