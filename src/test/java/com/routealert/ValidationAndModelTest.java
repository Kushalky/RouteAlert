package com.routealert;

import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.UserRole;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.InvalidLocationException;
import com.routealert.model.Admin;
import com.routealert.model.Contributor;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;
import com.routealert.model.User;
import com.routealert.security.PasswordUtil;
import com.routealert.service.EventService;
import com.routealert.service.ManualRouteSuggestionService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests verifying domain OOP polymorphism, coordinate & time-window validation,
 * Haversine distance calculations, and BCrypt password hashing without requiring a live DB.
 */
class ValidationAndModelTest {

    private final EventService eventService = new EventService(
            null, null, null, null, null, new ManualRouteSuggestionService()
    );

    @Test
    void polymorphicUserRolesBehaveDistinctly() {
        User contributor = User.ofRole(UserRole.CONTRIBUTOR);
        User admin = User.ofRole(UserRole.ADMIN);

        assertInstanceOf(Contributor.class, contributor);
        assertInstanceOf(Admin.class, admin);
        assertFalse(contributor.canModerateReports());
        assertTrue(admin.canModerateReports());
    }

    @Test
    void validateCoordinatesRejectsOutOfBoundsValues() {
        assertDoesNotThrow(() -> eventService.validateCoordinates(12.9716, 77.5946));
        assertThrows(InvalidLocationException.class, () -> eventService.validateCoordinates(95.0, 77.5946));
        assertThrows(InvalidLocationException.class, () -> eventService.validateCoordinates(12.9716, -181.0));
        assertThrows(InvalidLocationException.class, () -> eventService.validateCoordinates(null, 77.5946));
    }

    @Test
    void validateEventWindowRequiresEndAfterStart() {
        LocalDateTime now = LocalDateTime.now();
        assertDoesNotThrow(() -> eventService.validateEventWindow(now, now.plusHours(2)));
        assertThrows(InvalidEventException.class, () -> eventService.validateEventWindow(now, now));
        assertThrows(InvalidEventException.class, () -> eventService.validateEventWindow(now, now.minusMinutes(10)));
    }

    @Test
    void eventLifecycleAndReportableContractWorkCorrectly() {
        Event event = new Event();
        event.setTitle("Bridge Maintenance");
        event.setCategory(EventType.ROAD_REPAIRS);
        event.setLocationName("Hebbal");
        event.setStartTime(LocalDateTime.now().minusHours(1));
        event.setEndTime(LocalDateTime.now().plusHours(2));
        event.setStatus(ReportStatus.APPROVED);

        RoadClosure closure = new RoadClosure();
        closure.setRoadName("Bellary Road");
        event.setRoadClosure(closure);

        assertTrue(event.isVerified());
        assertTrue(event.isActiveAt(LocalDateTime.now()));
        assertTrue(event.getReportSummary().contains("Bellary Road"));
    }

    @Test
    void passwordUtilHashesAndVerifiesWithBCrypt() {
        PasswordUtil util = new PasswordUtil();
        String hash = util.hash("SecurePass#2026");

        assertNotEquals("SecurePass#2026", hash);
        assertTrue(hash.startsWith("$2"));
        assertTrue(util.matches("SecurePass#2026", hash));
        assertFalse(util.matches("WrongPassword", hash));
    }

    @Test
    void haversineDistanceMatchesExpectedKilometers() {
        // ~5.6 km between MG Road (12.9756, 77.6066) and Silk Board (12.9177, 77.6238)
        double km = eventService.calculateDistanceKm(12.9756, 77.6066, 12.9177, 77.6238);
        assertTrue(km > 5.0 && km < 8.0);
    }
}
