package com.samarpit.sabha.servlet;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.CsrfUtil;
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
 * Pure Java 17+ Google OAuth 2.0 Authorization Code flow servlet.
 */
@WebServlet(urlPatterns = {"/auth/google", "/auth/google/callback"})
public class GoogleAuthServlet extends BaseServlet {
    private static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    private static final String OAUTH_STATE_KEY = "googleOAuthState";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final UserDAO userDAO = new UserDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        if ("/auth/google".equals(servletPath)) {
            startOAuth(req, resp);
        } else if ("/auth/google/callback".equals(servletPath)) {
            handleCallback(req, resp);
        } else {
            resp.sendRedirect(req.getContextPath() + "/login");
        }
    }

    private void startOAuth(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!DatabaseConfig.isGoogleOAuthConfigured()) {
            setFlash(req,
                    "Google Sign-In is not configured yet. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET (or google.client.id / google.client.secret in db.local.properties).",
                    "error");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        byte[] stateBytes = new byte[24];
        RANDOM.nextBytes(stateBytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes);
        req.getSession(true).setAttribute(OAUTH_STATE_KEY, state);

        String redirectUri = resolveRedirectUri(req);
        String authUrl = GOOGLE_AUTH_URL
                + "?client_id=" + enc(DatabaseConfig.getGoogleClientId())
                + "&redirect_uri=" + enc(redirectUri)
                + "&response_type=code"
                + "&scope=" + enc("openid email profile")
                + "&state=" + enc(state)
                + "&prompt=select_account";

        resp.sendRedirect(authUrl);
    }

    private void handleCallback(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!DatabaseConfig.isGoogleOAuthConfigured()) {
            setFlash(req, "Google Sign-In is not configured.", "error");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String oauthError = req.getParameter("error");
        if (oauthError != null && !oauthError.isBlank()) {
            setFlash(req, "Google Sign-In was cancelled or denied (" + oauthError + ").", "error");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        HttpSession session = req.getSession(false);
        String expectedState = session != null ? (String) session.getAttribute(OAUTH_STATE_KEY) : null;
        if (session != null) {
            session.removeAttribute(OAUTH_STATE_KEY);
        }
        String receivedState = req.getParameter("state");
        String code = req.getParameter("code");

        if (expectedState == null || receivedState == null
                || !MessageDigest.isEqual(expectedState.getBytes(StandardCharsets.UTF_8),
                receivedState.getBytes(StandardCharsets.UTF_8))
                || code == null || code.isBlank()) {
            setFlash(req, "Invalid Google OAuth state. Please try signing in again.", "error");
            resp.sendRedirect(req.getContextPath() + "/login");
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
                setFlash(req, "Failed to verify Google login token. Check your Client ID, Secret, and Redirect URI.", "error");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }

            Map<String, String> tokenMap = SimpleJson.parseFlatObject(tokenRes.body());
            String accessToken = tokenMap.get("access_token");
            if (accessToken == null || accessToken.isBlank()) {
                setFlash(req, "Google did not return an access token.", "error");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }

            // 2. Fetch verified Google user profile
            HttpRequest userReq = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_USERINFO_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET()
                    .build();

            HttpResponse<String> userRes = HTTP.send(userReq, HttpResponse.BodyHandlers.ofString());
            if (userRes.statusCode() < 200 || userRes.statusCode() >= 300) {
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
                setFlash(req, "Your Google account must have a verified email address.", "error");
                resp.sendRedirect(req.getContextPath() + "/login");
                return;
            }

            // 3. Upsert user in MySQL & establish authenticated session
            UserDAO.OAuthUpsertResult result = userDAO.findOrCreateGoogleUser(email, name, googleSub, picture);
            User user = result.user();
            if (result.created() && !user.isAdmin()) {
                logDAO.log(user, "Allowance Request Registered",
                        "New user " + user.getName() + " (" + user.getEmail() + ") signed in via Google and was added to pending requests.");
            }

            HttpSession activeSession = req.getSession(true);
            try {
                req.changeSessionId();
            } catch (IllegalStateException ignored) {
            }
            activeSession.setAttribute("userId", user.getId());
            CsrfUtil.getOrCreateToken(activeSession);

            setFlash(req, "Signed in with Google as " + user.getEmail(), "ok");
            resp.sendRedirect(req.getContextPath() + "/sabhas");
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            setFlash(req, "Google Sign-In interrupted. Please try again.", "error");
            resp.sendRedirect(req.getContextPath() + "/login");
        } catch (SQLException | IOException ex) {
            setFlash(req, "Google Sign-In error: " + ex.getMessage(), "error");
            resp.sendRedirect(req.getContextPath() + "/login");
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
