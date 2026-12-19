package com.samarpit.sabha.servlet;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.dao.CalendarReminderDAO;
import com.samarpit.sabha.dao.SabhaDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.Sabha;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.CsrfUtil;
import com.samarpit.sabha.util.GoogleCalendarService;
import com.samarpit.sabha.util.SimpleJson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

/**
 * Pure Java 17+ Google OAuth 2.0 Authorization Code flow servlet:
 * - /auth/google           : Sign-In with Google (openid email profile)
 * - /auth/google/calendar  : Incremental Google Calendar permission for Sabha reminders
 * - /auth/google/callback  : Handles OAuth callback + optional auto-reminder creation
 */
@WebServlet(urlPatterns = {"/auth/google", "/auth/google/calendar", "/auth/google/callback"})
public class GoogleAuthServlet extends BaseServlet {
    private static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    private static final String CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events";

    private static final String OAUTH_STATE_KEY = "googleOAuthState";
    private static final String OAUTH_PURPOSE_KEY = "googleOAuthPurpose";
    private static final String PENDING_CAL_SABHA_KEY = "pendingCalendarSabhaId";
    private static final String PENDING_CAL_PAGE_KEY = "pendingCalendarPage";

    public static final String CALENDAR_TOKEN_KEY = "googleCalendarAccessToken";
    public static final String CALENDAR_TOKEN_EXP_KEY = "googleCalendarTokenExpiresAt";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final UserDAO userDAO = new UserDAO();
    private final SabhaDAO sabhaDAO = new SabhaDAO();
    private final CalendarReminderDAO reminderDAO = new CalendarReminderDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        if ("/auth/google".equals(servletPath)) {
            startOAuth(req, resp, false);
        } else if ("/auth/google/calendar".equals(servletPath)) {
            startOAuth(req, resp, true);
        } else if ("/auth/google/callback".equals(servletPath)) {
            handleCallback(req, resp);
        } else {
            resp.sendRedirect(req.getContextPath() + "/login");
        }
    }

    private void startOAuth(HttpServletRequest req, HttpServletResponse resp, boolean forCalendar) throws IOException {
        if (!DatabaseConfig.isGoogleOAuthConfigured()) {
            setFlash(req,
                    "Google Sign-In is not configured yet. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET.",
                    "error");
            resp.sendRedirect(req.getContextPath() + (forCalendar ? "/sabhas" : "/login"));
            return;
        }

        HttpSession session = req.getSession(true);
        byte[] stateBytes = new byte[24];
        RANDOM.nextBytes(stateBytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes);
        session.setAttribute(OAUTH_STATE_KEY, state);
        session.setAttribute(OAUTH_PURPOSE_KEY, forCalendar ? "calendar" : "login");

        if (forCalendar) {
            Long sabhaId = parseLongOrNull(req.getParameter("sabhaId"));
            String page = req.getParameter("page");
            if (sabhaId != null) {
                session.setAttribute(PENDING_CAL_SABHA_KEY, sabhaId);
            }
            session.setAttribute(PENDING_CAL_PAGE_KEY,
                    ("past".equals(page) || "up".equals(page) || "cur".equals(page)) ? page : "cur");
        } else {
            session.removeAttribute(PENDING_CAL_SABHA_KEY);
            session.removeAttribute(PENDING_CAL_PAGE_KEY);
        }

        String scope = forCalendar
                ? "openid email profile " + CALENDAR_SCOPE
                : "openid email profile";
        String prompt = forCalendar ? "consent select_account" : "select_account";

        String redirectUri = resolveRedirectUri(req);
        String authUrl = GOOGLE_AUTH_URL
                + "?client_id=" + enc(DatabaseConfig.getGoogleClientId())
                + "&redirect_uri=" + enc(redirectUri)
                + "&response_type=code"
                + "&scope=" + enc(scope)
                + "&include_granted_scopes=true"
                + "&state=" + enc(state)
                + "&prompt=" + enc(prompt);

        resp.sendRedirect(authUrl);
    }

    private void handleCallback(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!DatabaseConfig.isGoogleOAuthConfigured()) {
            setFlash(req, "Google Sign-In is not configured.", "error");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        HttpSession session = req.getSession(false);
        String purpose = session != null ? (String) session.getAttribute(OAUTH_PURPOSE_KEY) : "login";
        boolean isCalendarFlow = "calendar".equals(purpose);
        Long pendingSabhaId = session != null ? (Long) session.getAttribute(PENDING_CAL_SABHA_KEY) : null;
        String pendingPage = session != null && session.getAttribute(PENDING_CAL_PAGE_KEY) instanceof String p ? p : "cur";

        String fallbackRedirect = isCalendarFlow ? ("/sabhas?page=" + pendingPage) : "/login";

        String oauthError = req.getParameter("error");
        if (oauthError != null && !oauthError.isBlank()) {
            clearPendingCalendar(session);
            setFlash(req, "Google authorization was cancelled or denied (" + oauthError + ").", "error");
            resp.sendRedirect(req.getContextPath() + fallbackRedirect);
            return;
        }

        String expectedState = session != null ? (String) session.getAttribute(OAUTH_STATE_KEY) : null;
        if (session != null) {
            session.removeAttribute(OAUTH_STATE_KEY);
            session.removeAttribute(OAUTH_PURPOSE_KEY);
        }
        String receivedState = req.getParameter("state");
        String code = req.getParameter("code");

        if (expectedState == null || receivedState == null
                || !MessageDigest.isEqual(expectedState.getBytes(StandardCharsets.UTF_8),
                receivedState.getBytes(StandardCharsets.UTF_8))
                || code == null || code.isBlank()) {
            clearPendingCalendar(session);
            setFlash(req, "Invalid Google OAuth state. Please try again.", "error");
            resp.sendRedirect(req.getContextPath() + fallbackRedirect);
            return;
        }

        try {
            // 1. Exchange authorization code for access token
            String formBody = "code=" + enc(code)
                    + "&client_id=" + enc(DatabaseConfig.getGoogleClientId())
                    + "&client_secret=" + enc(DatabaseConfig.getGoogleClientSecret())
                    + "&redirect_uri=" + enc(resolveRedirectUri(req))
                    + "&grant_type=authorization_code";

            HttpRequest tokenReq = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_TOKEN_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody))
                    .build();

            HttpResponse<String> tokenRes = HTTP.send(tokenReq, HttpResponse.BodyHandlers.ofString());
            if (tokenRes.statusCode() < 200 || tokenRes.statusCode() >= 300) {
                clearPendingCalendar(session);
                setFlash(req, "Failed to verify Google token. Check Client ID, Secret, and Redirect URI.", "error");
                resp.sendRedirect(req.getContextPath() + fallbackRedirect);
                return;
            }

            Map<String, String> tokenMap = SimpleJson.parseFlatObject(tokenRes.body());
            String accessToken = tokenMap.get("access_token");
            String grantedScope = tokenMap.getOrDefault("scope", "");
            long expiresInSec = 3500L;
            try {
                if (tokenMap.containsKey("expires_in")) {
                    expiresInSec = Math.max(60L, Long.parseLong(tokenMap.get("expires_in")) - 60L);
                }
            } catch (NumberFormatException ignored) {
            }

            if (accessToken == null || accessToken.isBlank()) {
                clearPendingCalendar(session);
                setFlash(req, "Google did not return an access token.", "error");
                resp.sendRedirect(req.getContextPath() + fallbackRedirect);
                return;
            }

            // 2. Establish or retain user session
            User currentUser = getCurrentUser(req);
            if (!isCalendarFlow || currentUser == null) {
                HttpRequest userReq = HttpRequest.newBuilder()
                        .uri(URI.create(GOOGLE_USERINFO_URL))
                        .timeout(Duration.ofSeconds(15))
                        .header("Authorization", "Bearer " + accessToken)
                        .GET()
                        .build();

                HttpResponse<String> userRes = HTTP.send(userReq, HttpResponse.BodyHandlers.ofString());
                if (userRes.statusCode() < 200 || userRes.statusCode() >= 300) {
                    clearPendingCalendar(session);
                    setFlash(req, "Failed to retrieve your Google profile.", "error");
                    resp.sendRedirect(req.getContextPath() + "/login");
                    return;
                }

                Map<String, String> profile = SimpleJson.parseFlatObject(userRes.body());
                String email = profile.get("email");
                String emailVerified = profile.get("email_verified");
                String googleSub = profile.get("sub");
                String name = profile.get("name");
                String picture = profile.get("picture");

                if (email == null || email.isBlank() || !"true".equalsIgnoreCase(emailVerified)) {
                    clearPendingCalendar(session);
                    setFlash(req, "Your Google account must have a verified email address.", "error");
                    resp.sendRedirect(req.getContextPath() + "/login");
                    return;
                }

                // New users join as regular approved Viewers (Admin requests are manual)
                UserDAO.OAuthUpsertResult result = userDAO.findOrCreateGoogleUser(email, name, googleSub, picture);
                currentUser = result.user();

                HttpSession activeSession = req.getSession(true);
                try {
                    req.changeSessionId();
                } catch (IllegalStateException ignored) {
                }
                activeSession.setAttribute("userId", currentUser.getId());
                CsrfUtil.getOrCreateToken(activeSession);
                session = activeSession;
            }

            // 3. Cache Google Calendar token in session if Calendar scope was granted
            if (isCalendarFlow || grantedScope.contains("calendar")) {
                session.setAttribute(CALENDAR_TOKEN_KEY, accessToken);
                session.setAttribute(CALENDAR_TOKEN_EXP_KEY, System.currentTimeMillis() + (expiresInSec * 1000L));
            }

            // 4. If user clicked "Remind in Google Calendar", create the reminder immediately
            if (isCalendarFlow && pendingSabhaId != null) {
                clearPendingCalendar(session);
                Sabha sabha = sabhaDAO.findById(pendingSabhaId);
                if (sabha != null && !sabha.isPast()) {
                    GoogleCalendarService.CalendarEventResult calRes =
                            GoogleCalendarService.createSabhaReminder(accessToken, sabha);
                    if (calRes.success()) {
                        reminderDAO.saveReminder(currentUser.getId(), sabha.getId(), calRes.eventId(), calRes.htmlLink());
                        setFlash(req, "🔔 Sabha reminder added to your Google Calendar (1h popup & 24h email)!", "ok");
                    } else {
                        setFlash(req, calRes.errorMessage(), "error");
                    }
                } else {
                    setFlash(req, "Sabha is no longer active for reminders.", "error");
                }
                resp.sendRedirect(req.getContextPath() + "/sabhas?page=" + pendingPage);
                return;
            }

            clearPendingCalendar(session);
            setFlash(req, "Signed in with Google as " + currentUser.getEmail(), "ok");
            resp.sendRedirect(req.getContextPath() + "/sabhas");
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            clearPendingCalendar(session);
            setFlash(req, "Google request interrupted. Please try again.", "error");
            resp.sendRedirect(req.getContextPath() + fallbackRedirect);
        } catch (SQLException | IOException ex) {
            clearPendingCalendar(session);
            setFlash(req, "Google error: " + ex.getMessage(), "error");
            resp.sendRedirect(req.getContextPath() + fallbackRedirect);
        }
    }

    private void clearPendingCalendar(HttpSession session) {
        if (session != null) {
            session.removeAttribute(PENDING_CAL_SABHA_KEY);
            session.removeAttribute(PENDING_CAL_PAGE_KEY);
        }
    }

    private String resolveRedirectUri(HttpServletRequest req) {
        String configured = DatabaseConfig.getGoogleRedirectUri();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        String forwardedProto = req.getHeader("X-Forwarded-Proto");
        String forwardedHost = req.getHeader("X-Forwarded-Host");
        String scheme = (forwardedProto != null && !forwardedProto.isBlank())
                ? forwardedProto.split(",")[0].trim()
                : req.getScheme();

        if (forwardedHost != null && !forwardedHost.isBlank()) {
            return scheme + "://" + forwardedHost.split(",")[0].trim()
                    + req.getContextPath() + "/auth/google/callback";
        }

        String host = req.getServerName();
        int port = req.getServerPort();
        boolean isDefaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        return scheme + "://" + host + (isDefaultPort ? "" : ":" + port)
                + req.getContextPath() + "/auth/google/callback";
    }

    private String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }
}
