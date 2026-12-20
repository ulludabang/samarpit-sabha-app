package com.samarpit.sabha.filter;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.CsrfUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

public class AuthFilter implements Filter {
    private final UserDAO userDAO = new UserDAO();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        // Defense-in-Depth HTTP security headers
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("X-Frame-Options", "DENY");
        resp.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        resp.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()");
        resp.setHeader("Content-Security-Policy",
                "default-src 'self'; "
                + "script-src 'self'; "
                + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                + "font-src 'self' https://fonts.gstatic.com; "
                + "img-src 'self' https://lh3.googleusercontent.com https://*.googleusercontent.com data:; "
                + "form-action 'self'; "
                + "frame-ancestors 'none'; "
                + "base-uri 'self'; "
                + "object-src 'none'");
        if (req.isSecure() || "https".equalsIgnoreCase(req.getHeader("X-Forwarded-Proto"))) {
            resp.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }

        String ctx = req.getContextPath();
        String path = req.getRequestURI().substring(ctx.length());

        // Static assets and health check bypass auth check
        if (path.startsWith("/assets/") || "/health".equals(path)) {
            chain.doFilter(request, response);
            return;
        }

        // Prevent caching of sensitive authenticated HTML responses
        resp.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        resp.setHeader("Pragma", "no-cache");

        HttpSession session = req.getSession(true);
        req.setAttribute("csrfToken", CsrfUtil.getOrCreateToken(session));
        req.setAttribute("masterAdminEmail", DatabaseConfig.getMasterAdminEmail());
        req.setAttribute("googleOAuthEnabled", DatabaseConfig.isGoogleOAuthConfigured());
        req.setAttribute("currentRoute", path);

        // Pop flash toast message on GET requests
        if ("GET".equalsIgnoreCase(req.getMethod())) {
            Object flashMsg = session.getAttribute("flashMsg");
            Object flashType = session.getAttribute("flashType");
            if (flashMsg != null) {
                req.setAttribute("flashMsg", flashMsg);
                req.setAttribute("flashType", flashType != null ? flashType : "info");
                session.removeAttribute("flashMsg");
                session.removeAttribute("flashType");
            }
        }

        boolean isLoginPage = "/login".equals(path) || "/register".equals(path);
        boolean isPublicAuthRoute = isLoginPage
                || "/auth/google".equals(path) || "/auth/google/callback".equals(path)
                || "/privacy".equals(path) || "/terms".equals(path);

        User currentUser = null;
        Object userIdObj = session.getAttribute("userId");
        if (userIdObj instanceof Long userId) {
            try {
                currentUser = userDAO.findById(userId);
            } catch (SQLException e) {
                req.setAttribute("dbError", "Database connection error: " + e.getMessage());
            }
        }

        if (currentUser != null) {
            req.setAttribute("currentUser", currentUser);
            if (currentUser.isAdmin()) {
                try {
                    req.setAttribute("pendingCount", userDAO.countPendingRequests());
                } catch (SQLException ignored) {
                    req.setAttribute("pendingCount", 0);
                }
            }
            if (isLoginPage && "GET".equalsIgnoreCase(req.getMethod())) {
                resp.sendRedirect(ctx + "/sabhas");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if (isPublicAuthRoute || "/logout".equals(path)) {
            chain.doFilter(request, response);
            return;
        }

        resp.sendRedirect(ctx + "/login");
    }
}
