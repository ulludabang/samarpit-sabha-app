package com.samarpit.sabha.e2e;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full HTTP End-to-End, Security Penetration, RBAC, and Regression Test Suite.
 * Target URL defaults to http://localhost:8080/samarpit-sabha (override via -Dtest.baseUrl=...).
 */
@DisplayName("Live HTTP E2E, Security & Regression Suite")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class LiveAppE2ETest {
    private static final Pattern CSRF_PATTERN = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");
    private static final Pattern EDIT_SABHA_PATTERN = Pattern.compile("data-act=\"editS\"\\s+data-id=\"(\\d+)\"[\\s\\S]*?data-topic=\"([^\"]+)\"");
    private static final Pattern EDIT_KID_ID_PATTERN = Pattern.compile("data-act=\"editC\"\\s+data-id=\"(\\d+)\"\\s+data-name=\"([^\"]+)\"");

    private static String baseUrl;
    private static String runTag;
    private static HttpClient anonClient;
    private static CookieManager adminCookies;
    private static HttpClient adminClient;
    private static HttpClient adminNoRedirectClient;
    private static String adminCsrf;

    @BeforeAll
    static void init() {
        baseUrl = System.getProperty("test.baseUrl", "http://localhost:8080/samarpit-sabha").replaceAll("/+$", "");
        runTag = UUID.randomUUID().toString().substring(0, 6);
        anonClient = newClient(false);
        adminCookies = new CookieManager();
        adminCookies.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        adminClient = HttpClient.newBuilder()
                .cookieHandler(adminCookies)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        adminNoRedirectClient = HttpClient.newBuilder()
                .cookieHandler(adminCookies)
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Test
    @Order(1)
    @DisplayName("Smoke: /health JSON & CDN Cache-Control on static assets")
    void healthAndCdnHeaders() throws Exception {
        HttpResponse<String> health = get(anonClient, "/health");
        assertEquals(200, health.statusCode());
        assertTrue(health.body().contains("\"status\":\"ok\""));
        assertTrue(health.body().contains("\"mysql\":\"up\""));
        assertTrue(health.body().contains("\"csp\":\"strict\""));
        assertTrue(health.body().contains("\"rateLimit\":\"active\""));

        HttpResponse<String> css = get(anonClient, "/assets/css/styles.css");
        assertEquals(200, css.statusCode());
        String cache = css.headers().firstValue("Cache-Control").orElse("");
        assertTrue(cache.contains("public") && cache.contains("max-age=86400"),
                "Static assets must expose CDN Cache-Control header");
    }

    @Test
    @Order(2)
    @DisplayName("Security: Strict CSP, HSTS, X-Frame-Options, Permissions-Policy, no-store")
    void securityHeadersEnforced() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/login"))
                .timeout(Duration.ofSeconds(10))
                .header("X-Forwarded-Proto", "https")
                .GET()
                .build();
        HttpResponse<String> resp = anonClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());

        String csp = resp.headers().firstValue("Content-Security-Policy").orElse("");
        assertTrue(csp.contains("script-src 'self'"), "CSP must block inline scripts");
        assertTrue(csp.contains("frame-ancestors 'none'"), "CSP must block framing");
        assertEquals("DENY", resp.headers().firstValue("X-Frame-Options").orElse(""));
        assertEquals("nosniff", resp.headers().firstValue("X-Content-Type-Options").orElse(""));
        assertTrue(resp.headers().firstValue("Strict-Transport-Security").orElse("").contains("max-age=31536000"));
        assertTrue(resp.headers().firstValue("Permissions-Policy").orElse("").contains("camera=()"));
        assertTrue(resp.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
    }

    @Test
    @Order(3)
    @DisplayName("Security: Unauthenticated requests to protected routes redirect to /login")
    void unauthenticatedRedirectsToLogin() throws Exception {
        for (String route : new String[]{"/sabhas", "/bhulku", "/attendance", "/logs", "/admin", "/profile"}) {
            HttpResponse<String> resp = get(anonClient, route);
            assertEquals(302, resp.statusCode(), "Expected 302 redirect on " + route);
            String loc = resp.headers().firstValue("Location").orElse("");
            assertTrue(loc.endsWith("/login"), "Expected redirect to /login for " + route + " but got " + loc);
        }

        // Public legal pages required for Google OAuth Verification must be accessible without login
        HttpResponse<String> privacy = get(anonClient, "/privacy");
        assertEquals(200, privacy.statusCode(), "/privacy must be publicly accessible without login");
        assertTrue(privacy.body().contains("Google API Services User Data Policy"));

        HttpResponse<String> terms = get(anonClient, "/terms");
        assertEquals(200, terms.statusCode(), "/terms must be publicly accessible without login");
        assertTrue(terms.body().contains("Terms of Service"));
    }

    @Test
    @Order(4)
    @DisplayName("Security: Brute-force lockout triggers HTTP 429 after 5 wrong logins")
    void bruteForceAccountLockout() throws Exception {
        HttpClient bfClient = newClient(true);
        HttpResponse<String> loginPage = get(bfClient, "/login");
        String csrf = extractCsrf(loginPage.body());
        String victim = "e2e_lock_" + runTag + "@example.com";

        for (int i = 1; i <= 5; i++) {
            HttpResponse<String> attempt = postForm(bfClient, "/login", Map.of(
                    "_csrf", csrf,
                    "email", victim,
                    "password", "WrongPass" + i
            ));
            assertEquals(200, attempt.statusCode());
        }

        HttpResponse<String> sixth = postForm(bfClient, "/login", Map.of(
                "_csrf", csrf,
                "email", victim,
                "password", "WrongPass6"
        ));
        assertEquals(429, sixth.statusCode(), "6th consecutive login must be locked with HTTP 429");
        assertTrue(sixth.body().contains("temporarily locked"));
    }

    @Test
    @Order(5)
    @DisplayName("Functional & Security: Admin login, CSRF rejection, XSS escaping, Bhulku CRUD")
    void adminLoginCsrfXssAndBhulkuCrud() throws Exception {
        HttpResponse<String> loginGet = get(adminClient, "/login");
        adminCsrf = extractCsrf(loginGet.body());

        HttpResponse<String> loginPost = postForm(adminClient, "/login", Map.of(
                "_csrf", adminCsrf,
                "email", "ulludabang@gmail.com",
                "password", "Admin@123"
        ));
        assertEquals(200, loginPost.statusCode());
        assertTrue(loginPost.body().contains("Sabha Schedule"));
        adminCsrf = extractCsrf(loginPost.body());

        // 1. CSRF forgery check
        String forgedName = "CSRF_FORGED_" + runTag;
        HttpResponse<String> forged = postForm(adminClient, "/bhulku", Map.of(
                "_csrf", "invalid-forged-token",
                "action", "save",
                "name", forgedName
        ));
        assertEquals(200, forged.statusCode());
        assertFalse(forged.body().contains(forgedName), "Forged CSRF POST must never create a record");

        // 2. XSS escaping + AES-256-GCM phone/address round-trip
        String xssName = "E2E_" + runTag + " <script>alert(1)</script>";
        String phone = "98700" + runTag.replaceAll("[^0-9]", "1");
        Map<String, String> kidForm = new LinkedHashMap<>();
        kidForm.put("_csrf", adminCsrf);
        kidForm.put("action", "save");
        kidForm.put("name", xssName);
        kidForm.put("cls", "6th");
        kidForm.put("age", "11");
        kidForm.put("phone", phone);
        kidForm.put("address", "Iraniwadi E2E Lane");

        HttpResponse<String> created = postForm(adminClient, "/bhulku", kidForm);
        assertEquals(200, created.statusCode());
        assertFalse(created.body().contains("<script>alert(1)</script>"), "Raw script tag must be escaped");
        assertTrue(created.body().contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(created.body().contains(phone), "Encrypted phone must decrypt transparently");

        // Search by decrypted phone
        HttpResponse<String> searchRes = get(adminClient, "/bhulku?q=" + enc(phone));
        assertEquals(200, searchRes.statusCode());
        assertTrue(searchRes.body().contains("Iraniwadi E2E Lane"));

        // Find created child ID & clean up later after Sabha/Attendance test
        String childId = findChildId(created.body(), "E2E_" + runTag);
        assertNotNull(childId, "Should find created Bhulku ID for cleanup");

        String sabhaId = null;
        try {
            // 3. Sabha CRUD + Attendance + Past-Sabha Lock Regression + ICS Download
            String sabhaTopic = "E2E Sabha " + runTag;
            Map<String, String> sabhaForm = new LinkedHashMap<>();
            sabhaForm.put("_csrf", adminCsrf);
            sabhaForm.put("action", "save");
            sabhaForm.put("date", LocalDate.now().plusDays(14).toString());
            sabhaForm.put("time", "17:30");
            sabhaForm.put("topic", sabhaTopic);
            sabhaForm.put("host", "Vakta " + runTag);
            sabhaForm.put("recap", "E2E recap");

            HttpResponse<String> sCreated = postForm(adminClient, "/sabhas", sabhaForm);
            assertEquals(200, sCreated.statusCode());

            String searchHtml = sCreated.body();
            if (!searchHtml.contains(sabhaTopic)) {
                HttpResponse<String> upPage = get(adminClient, "/sabhas?page=up");
                assertEquals(200, upPage.statusCode());
                searchHtml = upPage.body();
            }
            assertTrue(searchHtml.contains(sabhaTopic), "Created sabha must appear in Current or Upcoming tab");

            sabhaId = findSabhaIdByTopic(searchHtml, sabhaTopic);
            assertNotNull(sabhaId, "Created sabha ID must be present");

            // Download .ics invite with VALARM reminders
            HttpResponse<String> ics = get(adminClient, "/calendar/ics?sabhaId=" + sabhaId);
            assertEquals(200, ics.statusCode());
            assertTrue(ics.body().contains("BEGIN:VEVENT") && ics.body().contains("TRIGGER:-P1D"));

            // Mark attendance Present
            HttpResponse<String> att = postForm(adminClient, "/attendance", Map.of(
                    "_csrf", adminCsrf,
                    "action", "mark",
                    "sabhaId", sabhaId,
                    "childId", childId,
                    "status", "1"
            ));
            assertEquals(200, att.statusCode());
            assertTrue(att.body().contains("on-p"));

            // End Sabha -> moves to Past -> locks attendance modification
            HttpResponse<String> ended = postForm(adminClient, "/sabhas", Map.of(
                    "_csrf", adminCsrf,
                    "action", "end",
                    "id", sabhaId
            ));
            assertEquals(200, ended.statusCode());
            assertTrue(ended.body().contains("Ended"));

            HttpResponse<String> lockedAttempt = postForm(adminClient, "/attendance", Map.of(
                    "_csrf", adminCsrf,
                    "action", "mark",
                    "sabhaId", sabhaId,
                    "childId", childId,
                    "status", "0"
            ));
            assertEquals(200, lockedAttempt.statusCode());
            assertTrue(lockedAttempt.body().contains("Attendance Locked"), "Ended sabha attendance must stay locked");
        } finally {
            if (sabhaId != null) {
                postForm(adminClient, "/sabhas", Map.of("_csrf", adminCsrf, "action", "delete", "id", sabhaId, "page", "past"));
            }
            postForm(adminClient, "/bhulku", Map.of("_csrf", adminCsrf, "action", "delete", "id", childId));
        }
    }

    @Test
    @Order(6)
    @DisplayName("Regression: Zero 404s across all routes")
    void zero404AcrossAllRoutes() throws Exception {
        for (String route : new String[]{
                "/", "/sabhas", "/sabhas?page=cur", "/sabhas?page=up", "/sabhas?page=past",
                "/attendance", "/bhulku", "/logs", "/admin", "/profile", "/health",
                "/calendar/remind", "/calendar/sync-all", "/calendar/disconnect",
                "/calendar/ics?sabhaId=999999"
        }) {
            HttpResponse<String> resp = get(adminClient, route);
            assertEquals(200, resp.statusCode(), "Route must not return 404/500: " + route);
        }
    }

    @Test
    @Order(7)
    @DisplayName("Feature: Google Calendar Auto-Sync banner & offline OAuth consent redirect")
    void googleCalendarAutoSyncFlow() throws Exception {
        HttpResponse<String> sabhasPage = get(adminClient, "/sabhas");
        assertEquals(200, sabhasPage.statusCode());
        assertTrue(sabhasPage.body().contains("/calendar/sync-all"),
                "Sabhas page must render the Google Calendar Auto-Sync form");

        HttpResponse<String> oauthRedirect = get(adminNoRedirectClient, "/auth/google/calendar?syncAll=1");
        assertEquals(302, oauthRedirect.statusCode(), "Calendar OAuth endpoint must redirect to Google");
        String loc = oauthRedirect.headers().firstValue("Location").orElse("");
        assertTrue(loc.startsWith("https://accounts.google.com/o/oauth2/v2/auth"),
                "Expected Google OAuth URL, got: " + loc);
        assertTrue(loc.contains("access_type=offline"), "Calendar OAuth must request offline refresh token");
        assertTrue(loc.contains("calendar.events"), "Calendar OAuth must request calendar.events scope");

        // Regular Google Sign-In uses non-sensitive openid/email/profile so sign-in is never blocked
        HttpResponse<String> loginOauth = get(anonClient, "/auth/google");
        assertEquals(302, loginOauth.statusCode());
        String loginLoc = loginOauth.headers().firstValue("Location").orElse("");
        assertTrue(loginLoc.startsWith("https://accounts.google.com/o/oauth2/v2/auth")
                        && !loginLoc.contains("calendar.events"),
                "Google Sign-In must stay on non-sensitive scopes while /auth/google/calendar requests calendar.events");
    }

    @Test
    @Order(8)
    @DisplayName("Feature: Personal viewer dashboard (/profile) accessible via header profile pill")
    void personalProfileDashboard() throws Exception {
        HttpResponse<String> sabhasPage = get(adminClient, "/sabhas");
        assertEquals(200, sabhasPage.statusCode());
        assertTrue(sabhasPage.body().contains("/profile") && sabhasPage.body().contains("user-badge-link"),
                "Header profile pill must link to /profile");
        assertTrue(sabhasPage.body().contains("styles.css?v=20261220b"),
                "Stylesheet must include cache-busting query parameter");

        HttpResponse<String> profile = get(adminClient, "/profile");
        assertEquals(200, profile.statusCode());
        assertTrue(profile.body().contains("My Upcoming Sabha Reminders"));
        assertTrue(profile.body().contains("Account &amp; Role Access"));
        assertTrue(profile.body().contains("Latest Sabha Updates"));
        assertTrue(profile.body().contains("ulludabang@gmail.com"));
        String csrf = extractCsrf(profile.body());

        // Verify display name update round-trip & restore
        String tempName = "Master Admin " + runTag;
        HttpResponse<String> updated = postForm(adminClient, "/profile", Map.of(
                "_csrf", csrf,
                "action", "update-name",
                "name", tempName
        ));
        assertEquals(200, updated.statusCode());
        assertTrue(updated.body().contains(tempName));

        postForm(adminClient, "/profile", Map.of(
                "_csrf", extractCsrf(updated.body()),
                "action", "update-name",
                "name", "Master Admin"
        ));
    }

    // --- Helpers ---

    private static HttpClient newClient(boolean followRedirects) {
        CookieManager cm = new CookieManager();
        cm.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        return HttpClient.newBuilder()
                .cookieHandler(cm)
                .followRedirects(followRedirects ? HttpClient.Redirect.NORMAL : HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    private static HttpResponse<String> get(HttpClient client, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> postForm(HttpClient client, String path, Map<String, String> fields) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : fields.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(enc(e.getKey())).append('=').append(enc(e.getValue()));
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(sb.toString()))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private static String extractCsrf(String html) {
        Matcher m = CSRF_PATTERN.matcher(html);
        assertTrue(m.find(), "CSRF token missing in HTML response");
        return m.group(1);
    }

    private static String findSabhaIdByTopic(String html, String topic) {
        Matcher m = EDIT_SABHA_PATTERN.matcher(html);
        while (m.find()) {
            if (topic.equals(m.group(2))) {
                return m.group(1);
            }
        }
        return null;
    }

    private static String findChildId(String html, String namePrefix) {
        Matcher m = EDIT_KID_ID_PATTERN.matcher(html);
        while (m.find()) {
            if (m.group(2).contains(namePrefix)) {
                return m.group(1);
            }
        }
        return null;
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }
}
