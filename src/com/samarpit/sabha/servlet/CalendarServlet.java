package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.CalendarReminderDAO;
import com.samarpit.sabha.dao.SabhaDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.Sabha;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.GoogleCalendarService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/calendar/remind", "/calendar/sync-all", "/calendar/disconnect", "/calendar/ics"})
public class CalendarServlet extends BaseServlet {
    private final SabhaDAO sabhaDAO = new SabhaDAO();
    private final UserDAO userDAO = new UserDAO();
    private final CalendarReminderDAO reminderDAO = new CalendarReminderDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!"/calendar/ics".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + "/sabhas");
            return;
        }
        Long sabhaId = parseLongOrNull(req.getParameter("sabhaId"));
        if (sabhaId == null) {
            setFlash(req, "Sabha not found for calendar download.", "error");
            resp.sendRedirect(req.getContextPath() + "/sabhas");
            return;
        }
        try {
            Sabha s = sabhaDAO.findById(sabhaId);
            if (s == null) {
                setFlash(req, "Sabha not found for calendar download.", "error");
                resp.sendRedirect(req.getContextPath() + "/sabhas");
                return;
            }
            String ics = GoogleCalendarService.buildIcsContent(s);
            resp.setContentType("text/calendar; charset=UTF-8");
            resp.setHeader("Content-Disposition", "attachment; filename=\"samarpit-sabha-" + s.getId() + ".ics\"");
            resp.getWriter().write(ics);
        } catch (SQLException e) {
            throw new ServletException("Failed to generate calendar invite", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        String page = req.getParameter("page");
        String safePage = ("past".equals(page) || "up".equals(page) || "cur".equals(page)) ? page : "cur";
        String returnTo = req.getParameter("returnTo");
        boolean backToProfile = "/profile".equals(returnTo);
        String redirect = backToProfile ? "/profile" : ("/sabhas?page=" + safePage);
        String returnQuery = backToProfile ? "&returnTo=profile" : ("&page=" + safePage);

        if (!verifyCsrf(req, resp, redirect)) {
            return;
        }

        User user = getCurrentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        try {
            if ("/calendar/disconnect".equals(servletPath)) {
                userDAO.disableCalendarSync(user.getId());
                HttpSession session = req.getSession(false);
                if (session != null) {
                    session.removeAttribute(GoogleAuthServlet.CALENDAR_TOKEN_KEY);
                    session.removeAttribute(GoogleAuthServlet.CALENDAR_TOKEN_EXP_KEY);
                }
                setFlash(req, "Google Calendar auto-sync disconnected.", "ok");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }

            if ("/calendar/sync-all".equals(servletPath)) {
                String token = resolveAccessToken(req, user);
                if (token == null) {
                    resp.sendRedirect(req.getContextPath() + "/auth/google/calendar?syncAll=1" + returnQuery);
                    return;
                }
                int count = GoogleCalendarService.syncAllActiveSabhasForUser(user, token);
                setFlash(req, count > 0
                        ? "🔔 Synced " + count + " upcoming sabha(s) to your Google Calendar with reminders!"
                        : "🔔 Google Calendar is connected! Future sabhas will sync automatically.", "ok");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }

            // Single-sabha reminder (/calendar/remind)
            Long sabhaId = parseLongOrNull(req.getParameter("sabhaId"));
            if (sabhaId == null) {
                setFlash(req, "Sabha not found.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }

            Sabha sabha = sabhaDAO.findById(sabhaId);
            if (sabha == null) {
                setFlash(req, "Sabha not found.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }
            if (sabha.isPast()) {
                setFlash(req, "Reminders can only be set for current or upcoming sabhas.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }

            String token = resolveAccessToken(req, user);
            if (token == null) {
                resp.sendRedirect(req.getContextPath() + "/auth/google/calendar?sabhaId=" + sabhaId + returnQuery);
                return;
            }

            String existingEventId = reminderDAO.findEventId(user.getId(), sabha.getId());
            GoogleCalendarService.CalendarEventResult res =
                    GoogleCalendarService.upsertSabhaReminder(token, sabha, existingEventId);

            if (res.authExpired()) {
                clearSessionToken(req);
                resp.sendRedirect(req.getContextPath() + "/auth/google/calendar?sabhaId=" + sabhaId + returnQuery);
                return;
            }

            if (!res.success()) {
                setFlash(req, res.errorMessage(), "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }

            reminderDAO.saveReminder(user.getId(), sabha.getId(), res.eventId(), res.htmlLink());
            setFlash(req, "🔔 Sabha reminder added to your Google Calendar (1h popup & 24h email)!", "ok");
            resp.sendRedirect(req.getContextPath() + redirect);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            setFlash(req, "Calendar sync interrupted. Please try again.", "error");
            resp.sendRedirect(req.getContextPath() + redirect);
        } catch (SQLException e) {
            setFlash(req, "Database error: " + e.getMessage(), "error");
            resp.sendRedirect(req.getContextPath() + redirect);
        }
    }

    private String resolveAccessToken(HttpServletRequest req, User user) throws IOException, InterruptedException {
        HttpSession session = req.getSession(true);
        String token = (String) session.getAttribute(GoogleAuthServlet.CALENDAR_TOKEN_KEY);
        Long expiresAt = (Long) session.getAttribute(GoogleAuthServlet.CALENDAR_TOKEN_EXP_KEY);
        if (token != null && !token.isBlank() && (expiresAt == null || System.currentTimeMillis() < expiresAt)) {
            return token;
        }
        // Try silent refresh from encrypted stored refresh token
        if (user.isCalendarSyncEnabled() && user.getGoogleRefreshToken() != null
                && !user.getGoogleRefreshToken().isBlank() && !user.getGoogleRefreshToken().startsWith("[")) {
            String refreshed = GoogleCalendarService.refreshAccessToken(user.getGoogleRefreshToken());
            if (refreshed != null && !refreshed.isBlank()) {
                session.setAttribute(GoogleAuthServlet.CALENDAR_TOKEN_KEY, refreshed);
                session.setAttribute(GoogleAuthServlet.CALENDAR_TOKEN_EXP_KEY, System.currentTimeMillis() + 3300_000L);
                return refreshed;
            }
        }
        return null;
    }

    private void clearSessionToken(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.removeAttribute(GoogleAuthServlet.CALENDAR_TOKEN_KEY);
            session.removeAttribute(GoogleAuthServlet.CALENDAR_TOKEN_EXP_KEY);
        }
    }
}
