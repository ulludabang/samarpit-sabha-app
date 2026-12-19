package com.samarpit.sabha.util;

import com.samarpit.sabha.model.Sabha;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Integrates with Google Calendar API v3 (creating Sabha events with popup + email reminders)
 * and generates RFC 5545 .ics calendar invites with built-in VALARM reminders.
 */
public final class GoogleCalendarService {
    private static final String CALENDAR_EVENTS_URL =
            "https://www.googleapis.com/calendar/v3/calendars/primary/events";
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter RFC3339 = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter ICS_LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter ICS_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public record CalendarEventResult(
            boolean success,
            String eventId,
            String htmlLink,
            String errorMessage,
            boolean authExpired
    ) {}

    private GoogleCalendarService() {
    }

    public static CalendarEventResult createSabhaReminder(String accessToken, Sabha sabha)
            throws IOException, InterruptedException {
        LocalDateTime startLocal = LocalDateTime.of(sabha.getDate(), sabha.getEffectiveStartTime());
        ZonedDateTime start = startLocal.atZone(IST);
        ZonedDateTime end = start.plusMinutes(90);

        String summary = "SAMARPIT IRANIWADI Sabha: " + sabha.getTopic();
        StringBuilder desc = new StringBuilder();
        desc.append("Vakta: ").append(sabha.getHost() != null && !sabha.getHost().isBlank()
                ? sabha.getHost() : "Not assigned");
        if (sabha.getRecap() != null && !sabha.getRecap().isBlank()) {
            desc.append("\n\nDetails:\n").append(sabha.getRecap());
        }
        desc.append("\n\nScheduled via SAMARPIT IRANIWADI Sabha Register.");

        String payload = "{"
                + "\"summary\":" + jsonStr(summary) + ","
                + "\"location\":\"Samarpit Iraniwadi\","
                + "\"description\":" + jsonStr(desc.toString()) + ","
                + "\"start\":{\"dateTime\":" + jsonStr(start.format(RFC3339)) + ",\"timeZone\":\"Asia/Kolkata\"},"
                + "\"end\":{\"dateTime\":" + jsonStr(end.format(RFC3339)) + ",\"timeZone\":\"Asia/Kolkata\"},"
                + "\"reminders\":{\"useDefault\":false,\"overrides\":["
                + "{\"method\":\"popup\",\"minutes\":60},"
                + "{\"method\":\"email\",\"minutes\":1440}"
                + "]}"
                + "}";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(CALENDAR_EVENTS_URL))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() == 401) {
            return new CalendarEventResult(false, null, null, "Google Calendar permission expired.", true);
        }
        if (resp.statusCode() == 403) {
            String body = resp.body() != null ? resp.body() : "";
            if (body.contains("accessNotConfigured") || body.contains("Calendar API has not been used")) {
                return new CalendarEventResult(false, null, null,
                        "Google Calendar API is not enabled in Google Cloud Console yet. Use the quick Calendar link or enable Google Calendar API in GCP.",
                        false);
            }
            return new CalendarEventResult(false, null, null,
                    "Google Calendar access was not granted. Please reconnect with Calendar permission.",
                    true);
        }
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            return new CalendarEventResult(false, null, null,
                    "Could not create Google Calendar reminder (HTTP " + resp.statusCode() + ").",
                    false);
        }

        Map<String, String> parsed = SimpleJson.parseFlatObject(resp.body());
        return new CalendarEventResult(true, parsed.get("id"), parsed.get("htmlLink"), null, false);
    }

    public static String buildIcsContent(Sabha sabha) {
        LocalDateTime startLocal = LocalDateTime.of(sabha.getDate(), sabha.getEffectiveStartTime());
        LocalDateTime endLocal = startLocal.plusMinutes(90);
        String stamp = ZonedDateTime.now(ZoneId.of("UTC")).format(ICS_UTC);
        String summary = "SAMARPIT IRANIWADI Sabha: " + sabha.getTopic();
        StringBuilder desc = new StringBuilder();
        desc.append("Vakta: ").append(sabha.getHost() != null && !sabha.getHost().isBlank()
                ? sabha.getHost() : "Not assigned");
        if (sabha.getRecap() != null && !sabha.getRecap().isBlank()) {
            desc.append("\\n\\n").append(sabha.getRecap());
        }

        return "BEGIN:VCALENDAR\r\n"
                + "VERSION:2.0\r\n"
                + "PRODID:-//SAMARPIT IRANIWADI//Sabha Register//EN\r\n"
                + "CALSCALE:GREGORIAN\r\n"
                + "METHOD:PUBLISH\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:samarpit-sabha-" + sabha.getId() + "@samarpit-iraniwadi\r\n"
                + "DTSTAMP:" + stamp + "\r\n"
                + "DTSTART;TZID=Asia/Kolkata:" + startLocal.format(ICS_LOCAL) + "\r\n"
                + "DTEND;TZID=Asia/Kolkata:" + endLocal.format(ICS_LOCAL) + "\r\n"
                + "SUMMARY:" + escapeIcs(summary) + "\r\n"
                + "LOCATION:Samarpit Iraniwadi\r\n"
                + "DESCRIPTION:" + escapeIcs(desc.toString()) + "\r\n"
                + "BEGIN:VALARM\r\n"
                + "TRIGGER:-P1D\r\n"
                + "ACTION:DISPLAY\r\n"
                + "DESCRIPTION:Reminder: " + escapeIcs(summary) + " tomorrow\r\n"
                + "END:VALARM\r\n"
                + "BEGIN:VALARM\r\n"
                + "TRIGGER:-PT1H\r\n"
                + "ACTION:DISPLAY\r\n"
                + "DESCRIPTION:Reminder: " + escapeIcs(summary) + " starts in 1 hour\r\n"
                + "END:VALARM\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static String escapeIcs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n");
    }
}
