package com.samarpit.sabha.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SimpleJson OAuth Response Parser Tests")
class SimpleJsonTest {

    @Test
    void parsesGoogleOAuthAndUserInfoJson() {
        String json = "{\"sub\":\"109876\",\"email\":\"ulludabang@gmail.com\",\"email_verified\":true,"
                + "\"name\":\"Master \\\"Admin\\\" \\u0041\",\"nested\":{\"ignore\":[1,2,3]},\"expires_in\":3599}";
        Map<String, String> parsed = SimpleJson.parseFlatObject(json);

        assertEquals("109876", parsed.get("sub"));
        assertEquals("ulludabang@gmail.com", parsed.get("email"));
        assertEquals("true", parsed.get("email_verified"));
        assertEquals("Master \"Admin\" A", parsed.get("name"));
        assertEquals("3599", parsed.get("expires_in"));
        assertFalse(parsed.containsKey("nested"));
    }

    @Test
    void parsesGoogleCalendarApiEventResponse() {
        String json = "{\"kind\":\"calendar#event\",\"id\":\"evt_987654\",\"status\":\"confirmed\","
                + "\"htmlLink\":\"https://www.google.com/calendar/event?eid=YWJjMTIz\","
                + "\"summary\":\"Samarpit Sabha — Bhakti\","
                + "\"creator\":{\"email\":\"ulludabang@gmail.com\",\"self\":true},"
                + "\"start\":{\"dateTime\":\"2026-12-27T17:30:00+05:30\",\"timeZone\":\"Asia/Kolkata\"},"
                + "\"reminders\":{\"useDefault\":false,\"overrides\":[{\"method\":\"popup\",\"minutes\":60},{\"method\":\"email\",\"minutes\":1440}]}}";
        Map<String, String> parsed = SimpleJson.parseFlatObject(json);

        assertEquals("evt_987654", parsed.get("id"));
        assertEquals("confirmed", parsed.get("status"));
        assertEquals("https://www.google.com/calendar/event?eid=YWJjMTIz", parsed.get("htmlLink"));
        assertEquals("Samarpit Sabha — Bhakti", parsed.get("summary"));
        assertFalse(parsed.containsKey("creator"));
        assertFalse(parsed.containsKey("reminders"));
    }

    @Test
    void handlesNullAndMalformedInputSafely() {
        assertTrue(SimpleJson.parseFlatObject(null).isEmpty());
        assertTrue(SimpleJson.parseFlatObject("").isEmpty());
        assertTrue(SimpleJson.parseFlatObject("not json").isEmpty());
    }
}
