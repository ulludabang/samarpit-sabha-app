package com.samarpit.sabha.util;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.dao.CalendarReminderDAO;
import com.samarpit.sabha.dao.SabhaDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.Sabha;
import com.samarpit.sabha.model.User;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full Google Calendar API v3 integration:
 * - Creates, updates, and deletes Sabha events with 1-hour popup & 24-hour email reminders
 * - Refreshes AES-256-GCM encrypted offline tokens to auto-sync new/updated Sabhas to all subscribed viewers
 * - Generates RFC 5545 .ics calendar invites with built-in VALARM reminders
 */
public final class GoogleCalendarService {
    private static final String CALENDAR_EVENTS_URL =
            "https://www.googleapis.com/calendar/v3/calendars/primary/events";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter RFC3339 = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter ICS_LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter ICS_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private static final ExecutorService SYNC_POOL = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "sabha-gcal-sync");
        t.setDaemon(true);
        return t;
    });
    private static final ConcurrentHashMap<Long, Long> USER_SYNC_COOLDOWN = new ConcurrentHashMap<>();
    private static final long CATCHUP_COOLDOWN_MS = 60_000L;

    public record CalendarEventResult(
            boolean success,
            String eventId,
            String htmlLink,
            String errorMessage,
            boolean authExpired
    ) {}

    private GoogleCalendarService() {
    }

    public static String refreshAccessToken(String refreshToken) throws IOException, InterruptedException {
        if (refreshToken == null || refreshToken.isBlank() || !DatabaseConfig.isGoogleOAuthConfigured()) {
            return null;
        }
        String form = "client_id=" + enc(DatabaseConfig.getGoogleClientId())
                + "&client_secret=" + enc(DatabaseConfig.getGoogleClientSecret())
                + "&refresh_token=" + enc(refreshToken)
                + "&grant_type=refresh_token";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(GOOGLE_TOKEN_URL))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            return null;
        }
        Map<String, String> parsed = SimpleJson.parseFlatObject(resp.body());
        return parsed.get("access_token");
    }

    public static CalendarEventResult createSabhaReminder(String accessToken, Sabha sabha)
            throws IOException, InterruptedException {
        return upsertSabhaReminder(accessToken, sabha, null);
    }

    public static CalendarEventResult upsertSabhaReminder(String accessToken, Sabha sabha, String existingEventId)
            throws IOException, InterruptedException {
        String payload = buildEventJson(sabha);
        boolean isUpdate = existingEventId != null && !existingEventId.isBlank();
        String url = isUpdate
                ? CALENDAR_EVENTS_URL + "/" + enc(existingEventId)
                : CALENDAR_EVENTS_URL;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json; charset=UTF-8");

        HttpRequest req = isUpdate
                ? builder.method("PATCH", HttpRequest.BodyPublishers.ofString(payload)).build()
                : builder.POST(HttpRequest.BodyPublishers.ofString(payload)).build();

        HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());

        // If the user manually deleted the event in Google Calendar, re-create cleanly via POST
        if (isUpdate && (resp.statusCode() == 404 || resp.statusCode() == 410)) {
            return upsertSabhaReminder(accessToken, sabha, null);
        }
        if (resp.statusCode() == 401) {
            return new CalendarEventResult(false, null, null, "Google Calendar permission expired.", true);
        }
        if (resp.statusCode() == 403) {
            String body = resp.body() != null ? resp.body() : "";
            if (body.contains("accessNotConfigured") || body.contains("Calendar API has not been used")) {
                return new CalendarEventResult(false, null, null,
                        "Google Calendar API is not enabled in Google Cloud Console yet.",
                        false);
            }
            return new CalendarEventResult(false, null, null,
                    "Google Calendar access was not granted. Please reconnect with Calendar permission.",
                    true);
        }
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            return new CalendarEventResult(false, null, null,
                    "Could not sync Google Calendar reminder (HTTP " + resp.statusCode() + ").",
                    false);
        }

        Map<String, String> parsed = SimpleJson.parseFlatObject(resp.body());
        return new CalendarEventResult(true, parsed.get("id"), parsed.get("htmlLink"), null, false);
    }

    public static void deleteSabhaEvent(String accessToken, String googleEventId) {
        if (accessToken == null || accessToken.isBlank() || googleEventId == null || googleEventId.isBlank()) {
            return;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(CALENDAR_EVENTS_URL + "/" + enc(googleEventId)))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + accessToken)
                    .DELETE()
                    .build();
            HTTP.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
        }
    }

    /**
     * Syncs all current & upcoming Sabhas to a single user's Google Calendar using an active access token.
     */
    public static int syncAllActiveSabhasForUser(User user, String accessToken) {
        if (user == null || accessToken == null || accessToken.isBlank()) {
            return 0;
        }
        SabhaDAO sabhaDAO = new SabhaDAO();
        CalendarReminderDAO reminderDAO = new CalendarReminderDAO();
        int synced = 0;
        try {
            List<Sabha> all = sabhaDAO.findAllWithCounts();
            for (Sabha s : all) {
                if (s.isPast()) continue;
                String existingId = reminderDAO.findEventId(user.getId(), s.getId());
                CalendarEventResult res = upsertSabhaReminder(accessToken, s, existingId);
                if (res.success()) {
                    reminderDAO.saveReminder(user.getId(), s.getId(), res.eventId(), res.htmlLink());
                    synced++;
                }
            }
        } catch (Exception ignored) {
        }
        return synced;
    }

    /**
     * Non-blocking background sync of all active Sabhas for a newly connected/logged-in user.
     */
    public static void syncAllActiveSabhasForUserAsync(User user, String accessToken) {
        if (user == null || accessToken == null || accessToken.isBlank()) {
            return;
        }
        USER_SYNC_COOLDOWN.put(user.getId(), System.currentTimeMillis());
        SYNC_POOL.submit(() -> syncAllActiveSabhasForUser(user, accessToken));
    }

    /**
     * Silent automatic catch-up: if a connected user is missing calendar events for any active Sabha,
     * automatically creates them in the background using their stored AES-256-GCM refresh token.
     */
    public static void ensureUserSyncedAsync(User user, List<Sabha> activeSabhas, Map<Long, String> existingLinks) {
        if (user == null || !user.isCalendarSyncEnabled() || activeSabhas == null || activeSabhas.isEmpty()
                || !DatabaseConfig.isGoogleOAuthConfigured()) {
            return;
        }
        String rt = user.getGoogleRefreshToken();
        if (rt == null || rt.isBlank() || rt.startsWith("[")) {
            return;
        }
        boolean hasMissing = false;
        for (Sabha s : activeSabhas) {
            if (!s.isPast() && (existingLinks == null || !existingLinks.containsKey(s.getId()))) {
                hasMissing = true;
                break;
            }
        }
        if (!hasMissing) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = USER_SYNC_COOLDOWN.get(user.getId());
        if (last != null && (now - last) < CATCHUP_COOLDOWN_MS) {
            return;
        }
        USER_SYNC_COOLDOWN.put(user.getId(), now);

        SYNC_POOL.submit(() -> {
            CalendarReminderDAO reminderDAO = new CalendarReminderDAO();
            try {
                String accessToken = refreshAccessToken(rt);
                if (accessToken == null || accessToken.isBlank()) {
                    return;
                }
                for (Sabha s : activeSabhas) {
                    if (s.isPast()) continue;
                    if (reminderDAO.findEventId(user.getId(), s.getId()) != null) continue;
                    CalendarEventResult res = upsertSabhaReminder(accessToken, s, null);
                    if (res.success()) {
                        reminderDAO.saveReminder(user.getId(), s.getId(), res.eventId(), res.htmlLink());
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    /**
     * Asynchronously pushes a newly created or updated Sabha into EVERY opted-in viewer/admin's Google Calendar.
     */
    public static void syncSabhaToSubscribersAsync(Sabha sabha) {
        if (sabha == null || sabha.getId() <= 0 || sabha.isPast() || !DatabaseConfig.isGoogleOAuthConfigured()) {
            return;
        }
        SYNC_POOL.submit(() -> {
            UserDAO userDAO = new UserDAO();
            CalendarReminderDAO reminderDAO = new CalendarReminderDAO();
            try {
                List<User> subscribers = userDAO.findCalendarSubscribers();
                for (User u : subscribers) {
                    String refreshToken = u.getGoogleRefreshToken();
                    if (refreshToken == null || refreshToken.isBlank() || refreshToken.startsWith("[")) {
                        continue;
                    }
                    String accessToken = refreshAccessToken(refreshToken);
                    if (accessToken == null || accessToken.isBlank()) {
                        continue;
                    }
                    String existingEventId = reminderDAO.findEventId(u.getId(), sabha.getId());
                    CalendarEventResult res = upsertSabhaReminder(accessToken, sabha, existingEventId);
                    if (res.success()) {
                        reminderDAO.saveReminder(u.getId(), sabha.getId(), res.eventId(), res.htmlLink());
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    /**
     * Asynchronously removes a deleted Sabha event from all subscribed users' Google Calendars.
     */
    public static void deleteSabhaForSubscribersAsync(Map<Long, String> eventIdsByUser) {
        if (eventIdsByUser == null || eventIdsByUser.isEmpty() || !DatabaseConfig.isGoogleOAuthConfigured()) {
            return;
        }
        SYNC_POOL.submit(() -> {
            UserDAO userDAO = new UserDAO();
            try {
                for (Map.Entry<Long, String> entry : eventIdsByUser.entrySet()) {
                    User u = userDAO.findById(entry.getKey());
                    if (u == null || !u.isCalendarSyncEnabled()) continue;
                    String rt = u.getGoogleRefreshToken();
                    if (rt == null || rt.isBlank() || rt.startsWith("[")) continue;
                    String accessToken = refreshAccessToken(rt);
                    if (accessToken != null && !accessToken.isBlank()) {
                        deleteSabhaEvent(accessToken, entry.getValue());
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    public static void shutdown() {
        SYNC_POOL.shutdownNow();
    }

    private static String buildEventJson(Sabha sabha) {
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

        return "{"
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

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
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
