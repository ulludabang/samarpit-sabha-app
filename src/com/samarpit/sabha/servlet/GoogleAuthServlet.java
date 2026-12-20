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
 * - /auth/google/calendar  : Offline Google Calendar consent for automatic Sabha reminders
 * - /auth/google/callback  : Handles OAuth callback + stores AES-256-GCM refresh token + immediate sync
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
    private static final String PENDING_CAL_SYNC_ALL_KEY = "pendingCalendarSyncAll";
    private static final String PENDING_CAL_PAGE_KEY = "pendingCalendarPage";
    private static final String PENDING_CAL_RETURN_KEY = "pendingCalendarReturnTo";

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
            boolean syncAll = "1".equals(req.getParameter("syncAll")) || sabhaId == null;
            String page = req.getParameter("page");
            if (sabhaId != null) {
                session.setAttribute(PENDING_CAL_SABHA_KEY, sabhaId);
            } else {
                session.removeAttribute(PENDING_CAL_SABHA_KEY);
            }
            session.setAttribute(PENDING_CAL_SYNC_ALL_KEY, syncAll);
            session.setAttribute(PENDING_CAL_PAGE_KEY,
                    ("past".equals(page) || "up".equals(page) || "cur".equals(page)) ? page : "cur");
            String returnTo = req.getParameter("returnTo");
            session.setAttribute(PENDING_CAL_RETURN_KEY,
                    ("profile".equals(returnTo) || "/profile".equals(returnTo)) ? "/profile" : null);
        } else {
            clearPendingCalendar(session);
        }

        String scope = forCalendar
                ? "openid email profile " + CALENDAR_SCOPE
                : "openid email profile";
        String prompt = forCalendar ? "consent select_account" : "select_account";

        String redirectUri = resolveRedirectUri(req);
        StringBuilder authUrl = new StringBuilder(GOOGLE_AUTH_URL)
                .append("?client_id=").append(enc(DatabaseConfig.getGoogleClientId()))
                .append("&redirect_uri=").append(enc(redirectUri))
                .append("&response_type=code")
                .append("&scope=").append(enc(scope))
                .append("&include_granted_scopes=true")
                .append("&state=").append(enc(state))
                .append("&prompt=").append(enc(prompt));
        if (forCalendar) {
            authUrl.append("&access_type=offline");
        }

        resp.sendRedirect(authUrl.toString());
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
        boolean pendingSyncAll = session != null && Boolean.TRUE.equals(session.getAttribute(PENDING_CAL_SYNC_ALL_KEY));
        String pendingPage = session != null && session.getAttribute(PENDING_CAL_PAGE_KEY) instanceof String p ? p : "cur";
        String pendingReturn = session != null && session.getAttribute(PENDING_CAL_RETURN_KEY) instanceof String r ? r : null;
        String calendarRedirect = "/profile".equals(pendingReturn) ? "/profile" : ("/sabhas?page=" + pendingPage);

        String fallbackRedirect = isCalendarFlow ? calendarRedirect : "/login";

        String oauthError = req.getParameter("error");
        if (oauthError != null && !oauthError.isBlank()) {
            clearPendingCalendar(session);
            String msg = "access_denied".equalsIgnoreCase(oauthError)
                    ? "Google access was denied. Make sure the OAuth app is published (or your email is added under Test Users) in Google Cloud Console."
                    : "Google authorization was cancelled or denied (" + oauthError + ").";
            setFlash(req, msg, "error");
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
            String refreshToken = tokenMap.get("refresh_token");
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

            // Establish or retain user session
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

            // Cache access token & persist AES-256-GCM encrypted refresh token for automatic Sabha sync
            if (isCalendarFlow || grantedScope.contains("calendar")) {
                session.setAttribute(CALENDAR_TOKEN_KEY, accessToken);
                session.setAttribute(CALENDAR_TOKEN_EXP_KEY, System.currentTimeMillis() + (expiresInSec * 1000L));
                userDAO.enableCalendarSync(currentUser.getId(), refreshToken);
            }

            if (isCalendarFlow) {
                clearPendingCalendar(session);
                if (pendingSabhaId != null) {
                    Sabha sabha = sabhaDAO.findById(pendingSabhaId);
                    if (sabha != null && !sabha.isPast()) {
                        String existingEventId = reminderDAO.findEventId(currentUser.getId(), sabha.getId());
                        GoogleCalendarService.CalendarEventResult calRes =
                                GoogleCalendarService.upsertSabhaReminder(accessToken, sabha, existingEventId);
                        if (calRes.success()) {
                            reminderDAO.saveReminder(currentUser.getId(), sabha.getId(), calRes.eventId(), calRes.htmlLink());
                            setFlash(req, "🔔 Reminder added to your Google Calendar (1h popup & 24h email) & Auto-Sync enabled!", "ok");
                        } else {
                            setFlash(req, calRes.errorMessage(), "error");
                        }
                    } else {
                        setFlash(req, "Sabha is no longer active for reminders.", "error");
                    }
                } else if (pendingSyncAll) {
                    int count = GoogleCalendarService.syncAllActiveSabhasForUser(currentUser, accessToken);
                    setFlash(req, count > 0
                            ? "🔔 Google Calendar Auto-Sync active! Synced " + count + " upcoming sabha(s) with reminders."
                            : "🔔 Google Calendar Auto-Sync enabled! Future sabhas will automatically appear in your calendar.", "ok");
                }
                resp.sendRedirect(req.getContextPath() + calendarRedirect);
                return;
            }

            clearPendingCalendar(session);
            if (grantedScope.contains("calendar")) {
                GoogleCalendarService.syncAllActiveSabhasForUserAsync(currentUser, accessToken);
                setFlash(req, "Signed in with Google! Automatic Calendar reminders are now active.", "ok");
            } else {
                setFlash(req, "Signed in with Google as " + currentUser.getEmail(), "ok");
            }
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
            session.removeAttribute(PENDING_CAL_SYNC_ALL_KEY);
            session.removeAttribute(PENDING_CAL_PAGE_KEY);
            session.removeAttribute(PENDING_CAL_RETURN_KEY);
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
