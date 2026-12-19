package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.CsrfUtil;
import com.samarpit.sabha.util.PasswordUtil;
import com.samarpit.sabha.util.SecurityGuard;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/login", "/register", "/logout"})
public class AuthServlet extends BaseServlet {
    private final UserDAO userDAO = new UserDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        if ("/logout".equals(servletPath)) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        String mode = "/register".equals(servletPath) || "register".equals(req.getParameter("mode"))
                ? "register" : "login";
        req.setAttribute("authMode", mode);
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();

        if ("/logout".equals(servletPath)) {
            if (verifyCsrf(req, resp, "/sabhas")) {
                HttpSession session = req.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                setFlash(req, "Signed out successfully", "ok");
                resp.sendRedirect(req.getContextPath() + "/login");
            }
            return;
        }

        if (!verifyCsrf(req, resp, "/login")) {
            return;
        }

        if ("/login".equals(servletPath)) {
            handleLogin(req, resp);
        } else if ("/register".equals(servletPath)) {
            handleRegister(req, resp);
        }
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String email = req.getParameter("email");
        String password = req.getParameter("password");

        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            req.setAttribute("authMode", "login");
            req.setAttribute("errorMsg", "Please enter both email and password.");
            req.setAttribute("formEmail", email);
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
            return;
        }

        String clientIp = resolveClientIp(req);
        long lockMins = SecurityGuard.getLockoutMinutesRemaining(email, clientIp);
        if (lockMins > 0) {
            resp.setStatus(429);
            req.setAttribute("authMode", "login");
            req.setAttribute("errorMsg",
                    "Too many failed login attempts. Account temporarily locked for " + lockMins + " minute(s).");
            req.setAttribute("formEmail", email);
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
            return;
        }

        try {
            User user = userDAO.findByEmail(email);
            if (user == null || user.getPasswordHash() == null || !PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                boolean lockedNow = SecurityGuard.recordLoginFailure(email, clientIp);
                if (lockedNow) {
                    logDAO.log(null, "Security Alert: Login lockout",
                            "Email " + email.trim() + " locked for 15m from IP " + clientIp);
                }
                req.setAttribute("authMode", "login");
                req.setAttribute("errorMsg", lockedNow
                        ? "Too many failed attempts. Please wait 15 minutes before trying again."
                        : "Invalid email or password.");
                req.setAttribute("formEmail", email);
                req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
                return;
            }

            SecurityGuard.clearLoginFailures(email, clientIp);
            establishSession(req, user);
            setFlash(req, "Signed in as " + user.getEmail(), "ok");
            resp.sendRedirect(req.getContextPath() + "/sabhas");
        } catch (SQLException e) {
            req.setAttribute("authMode", "login");
            req.setAttribute("errorMsg", "Database error: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
        }
    }

    private String resolveClientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String name = req.getParameter("name");
        String email = req.getParameter("email");
        String password = req.getParameter("password");

        if (name == null || name.isBlank() || email == null || email.isBlank() || password == null || password.length() < 6) {
            req.setAttribute("authMode", "register");
            req.setAttribute("errorMsg", "Please provide your name, a valid email, and a password of at least 6 characters.");
            req.setAttribute("formName", name);
            req.setAttribute("formEmail", email);
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
            return;
        }

        try {
            User user = userDAO.register(email, name, password);
            establishSession(req, user);
            setFlash(req, "Account created! Signed in as " + user.getEmail(), "ok");
            resp.sendRedirect(req.getContextPath() + "/sabhas");
        } catch (IllegalStateException ex) {
            req.setAttribute("authMode", "register");
            req.setAttribute("errorMsg", ex.getMessage());
            req.setAttribute("formName", name);
            req.setAttribute("formEmail", email);
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("authMode", "register");
            req.setAttribute("errorMsg", "Database error: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
        }
    }

    private void establishSession(HttpServletRequest req, User user) {
        HttpSession session = req.getSession(true);
        try {
            req.changeSessionId();
        } catch (IllegalStateException ignored) {
            // Fallback if session was just created
        }
        session.setAttribute("userId", user.getId());
        CsrfUtil.getOrCreateToken(session);
    }
}
