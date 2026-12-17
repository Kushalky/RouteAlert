package com.routealert.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.routealert.config.AiConfig;
import com.routealert.dao.DatabaseConnection;
import com.routealert.dao.EventDAO;
import com.routealert.enums.AchievementLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.RewardActionType;
import com.routealert.model.Event;
import com.routealert.model.RoadClosure;
import com.routealert.model.RouteSearchResult;
import com.routealert.model.RouteSearchResult.LatLng;
import com.routealert.model.RouteSearchResult.MatchedDisruption;
import com.routealert.service.RouteAlertAiService.AiChatResponse;
import com.routealert.service.RouteAlertAiService.RoutePair;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RewardsAndAiTest {

    @Test
    void verifiesAchievementLevelThresholdsAndPointValues() {
        assertEquals(50, RewardActionType.APPROVED_REPORT.getPoints());
        assertEquals(10, RewardActionType.CONFIRMED_DISRUPTION.getPoints());
        assertEquals(15, RewardActionType.ROAD_STATUS_UPDATE.getPoints());
        assertEquals(5, RewardActionType.HELPFUL_FEEDBACK.getPoints());

        assertEquals(AchievementLevel.BRONZE, AchievementLevel.forPoints(0));
        assertEquals(AchievementLevel.BRONZE, AchievementLevel.forPoints(199));
        assertEquals(AchievementLevel.SILVER, AchievementLevel.forPoints(200));
        assertEquals(AchievementLevel.SILVER, AchievementLevel.forPoints(499));
        assertEquals(AchievementLevel.GOLD, AchievementLevel.forPoints(500));
        assertEquals(AchievementLevel.GOLD, AchievementLevel.forPoints(999));
        assertEquals(AchievementLevel.CHAMPION, AchievementLevel.forPoints(1000));
    }

    @Test
    void onlyApprovedReportsAreEligibleForSubmissionPoints() {
        RewardService rewardService = new RewardService(null, null, null);
        assertTrue(rewardService.isReportRewardEligible(ReportStatus.APPROVED));
        assertFalse(rewardService.isReportRewardEligible(ReportStatus.PENDING));
        assertFalse(rewardService.isReportRewardEligible(ReportStatus.REJECTED));
        assertFalse(rewardService.isReportRewardEligible(ReportStatus.EXPIRED));
    }

    @Test
    void extractsNaturalLanguageSourceAndDestinationAndGroundsReplies() {
        StubEventDAO stubEventDAO = new StubEventDAO();
        I18nService i18n = new I18nService();
        ObjectMapper mapper = new ObjectMapper();
        StubRouteSearchService stubSearch = new StubRouteSearchService(stubEventDAO, mapper);
        RouteAlertAiService aiService = new RouteAlertAiService(
                new AiConfig(), stubSearch, stubEventDAO, i18n, mapper);

        Optional<RoutePair> pair = aiService.extractRoutePair(
                "I want to travel from Bengaluru to Mysuru. Are there any disruptions?");
        assertTrue(pair.isPresent());
        assertEquals("Bengaluru", pair.get().source());
        assertEquals("Mysuru", pair.get().destination());

        // Clear route case
        stubSearch.nextClear = true;
        AiChatResponse clearResp = aiService.askAssistant(
                "I want to travel from Bengaluru to Mysuru. Are there any disruptions?",
                null, Locale.ENGLISH);
        assertTrue(clearResp.replyText().contains("No reported disruptions found"));

        // Disrupted route case with alternative
        stubSearch.nextClear = false;
        AiChatResponse disruptedResp = aiService.askAssistant(
                "Check Majestic to Hebbal", null, Locale.ENGLISH);
        assertTrue(disruptedResp.replyText().contains("Sampige Road"));
        assertTrue(disruptedResp.replyText().contains("Alternative Route Calculated"));
    }

    private static class StubEventDAO extends EventDAO {
        StubEventDAO() {
            super((DatabaseConnection) null);
        }

        @Override
        public List<Event> findActiveAndUpcomingApprovedEvents() {
            return List.of();
        }

        @Override
        public List<String> findDistinctPublicLocations() {
            return List.of();
        }
    }

    private static class StubRouteSearchService extends RouteSearchService {
        boolean nextClear = true;

        StubRouteSearchService(EventDAO eventDAO, ObjectMapper objectMapper) {
            super(eventDAO, null, objectMapper);
        }

        @Override
        public RouteSearchResult searchRoute(String rawSource, String rawDestination) {
            if (nextClear) {
                return new RouteSearchResult(
                        RouteSearchResult.Status.NO_DISRUPTIONS_FOUND,
                        rawSource, rawDestination,
                        new LatLng(12.9716, 77.5946), new LatLng(12.2958, 76.6394),
                        List.of(new LatLng(12.9716, 77.5946), new LatLng(12.2958, 76.6394)),
                        145.0, 180, false,
                        "No reported disruptions found.",
                        List.of()
                );
            }
            Event ev = new Event();
            ev.setEventId(1L);
            ev.setTitle("Temple Procession");
            ev.setCategory(EventType.RELIGIOUS_PROCESSION);
            ev.setLocationName("Malleshwaram");
            ev.setStartTime(LocalDateTime.now().minusHours(1));
            ev.setEndTime(LocalDateTime.now().plusHours(3));
            ev.setStatus(ReportStatus.APPROVED);
            RoadClosure rc = new RoadClosure();
            rc.setRoadName("Sampige Road");
            ev.setRoadClosure(rc);

            RouteSearchResult res = new RouteSearchResult(
                    RouteSearchResult.Status.DISRUPTIONS_FOUND,
                    rawSource, rawDestination,
                    new LatLng(12.9767, 77.5713), new LatLng(13.0358, 77.5970),
                    List.of(new LatLng(12.9767, 77.5713), new LatLng(13.0358, 77.5970)),
                    9.2, 22, false,
                    "1 disruption found.",
                    List.of(new MatchedDisruption(ev, 0.12))
            );
            res.attachAlternativeRoute(
                    List.of(new LatLng(12.9767, 77.5713), new LatLng(13.01, 77.61), new LatLng(13.0358, 77.5970)),
                    10.8, 26, "Detour via outer bypass"
            );
            return res;
        }
    }
}
