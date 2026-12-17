package com.routealert.service;

import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class I18nServiceTest {

    private final I18nService i18n = new I18nService();

    @Test
    void loadsEnglishKannadaHindiAndTamilBundlesWithCorrectScripts() {
        assertEquals("Check your route", i18n.get(Locale.ENGLISH, "home.title"));
        assertEquals("ನಿಮ್ಮ ಮಾರ್ಗವನ್ನು ಪರಿಶೀಲಿಸಿ", i18n.get(I18nService.LOCALE_KN, "home.title"));
        assertEquals("अपना मार्ग जांचें", i18n.get(I18nService.LOCALE_HI, "home.title"));
        assertEquals("உங்கள் வழியைச் சரிபார்க்கவும்", i18n.get(I18nService.LOCALE_TA, "home.title"));
    }

    @Test
    void translatesLanguageDisplayNamesAndEnums() {
        assertEquals("English", i18n.getLanguageDisplayName("en"));
        assertEquals("ಕನ್ನಡ", i18n.getLanguageDisplayName("kn"));
        assertEquals("हिन्दी", i18n.getLanguageDisplayName("hi"));
        assertEquals("தமிழ்", i18n.getLanguageDisplayName("ta"));

        assertNotEquals("category.ROAD_CONSTRUCTION",
                I18nService.trEventType(I18nService.LOCALE_KN, EventType.ROAD_CONSTRUCTION));
        assertNotEquals("status.APPROVED",
                I18nService.trReportStatus(I18nService.LOCALE_HI, ReportStatus.APPROVED));
    }

    @Test
    void formatsParameterizedMessagesSafely() {
        String formatted = i18n.get(Locale.ENGLISH, "events.count", 4);
        assertEquals("4 verified disruption(s) found", formatted);

        String cta = i18n.get(Locale.ENGLISH, "home.cta.title");
        assertEquals("Help Others Travel Smarter.", cta);
    }
}
