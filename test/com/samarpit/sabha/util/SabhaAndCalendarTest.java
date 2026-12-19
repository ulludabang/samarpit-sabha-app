package com.samarpit.sabha.util;

import com.samarpit.sabha.model.Sabha;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Sabha Schedule, Google Calendar & ICS Tests")
class SabhaAndCalendarTest {

    @Test
    void classifiesPastEndedAndUpcomingSabhas() {
        Sabha future = new Sabha();
        future.setDate(LocalDate.now().plusDays(3));
        future.setEnded(false);
        assertFalse(future.isPast());

        Sabha endedToday = new Sabha();
        endedToday.setDate(LocalDate.now());
        endedToday.setEnded(true);
        assertTrue(endedToday.isPast());

        Sabha yesterday = new Sabha();
        yesterday.setDate(LocalDate.now().minusDays(1));
        yesterday.setEnded(false);
        assertTrue(yesterday.isPast());
    }

    @Test
    void generatesValidGoogleCalendarLinkAndIcsWithAlarms() {
        Sabha s = new Sabha();
        s.setId(42L);
        s.setDate(LocalDate.of(2027, 1, 10));
        s.setTime(LocalTime.of(17, 30));
        s.setTopic("Bhakti & Discipline");
        s.setHost("Utkarsh Bhai");
        s.setRecap("Bring notebooks, stay on time");

        String url = s.getGoogleCalendarUrl();
        assertTrue(url.startsWith("https://calendar.google.com/calendar/render?action=TEMPLATE"));
        assertTrue(url.contains("20270110T173000/20270110T190000"));
        assertTrue(url.contains("ctz=Asia/Kolkata"));
        assertEquals("5:30 PM", s.getFormattedTime());

        String ics = GoogleCalendarService.buildIcsContent(s);
        assertTrue(ics.contains("BEGIN:VCALENDAR"));
        assertTrue(ics.contains("BEGIN:VEVENT"));
        assertTrue(ics.contains("UID:samarpit-sabha-42@samarpit-iraniwadi"));
        assertTrue(ics.contains("DTSTART;TZID=Asia/Kolkata:20270110T173000"));
        assertTrue(ics.contains("DTEND;TZID=Asia/Kolkata:20270110T190000"));
        assertTrue(ics.contains("TRIGGER:-P1D"));
        assertTrue(ics.contains("TRIGGER:-PT1H"));
        assertTrue(ics.contains("END:VCALENDAR"));
    }

    @Test
    void formatsRelativeTimeCleanly() {
        assertEquals("Just now", TimeUtil.timeAgo(Timestamp.from(Instant.now().minusSeconds(10))));
        assertEquals("5m ago", TimeUtil.timeAgo(Timestamp.from(Instant.now().minusSeconds(310))));
        assertEquals("3h ago", TimeUtil.timeAgo(Timestamp.from(Instant.now().minusSeconds(3 * 3600 + 20))));
    }
}
