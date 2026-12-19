package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.CalendarReminderDAO;
import com.samarpit.sabha.dao.SabhaDAO;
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

@WebServlet(urlPatterns = {"/calendar/remind", "/calendar/ics"})
public class CalendarServlet extends BaseServlet {
    private final SabhaDAO sabhaDAO = new SabhaDAO();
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
        String page = req.getParameter("page");
        String safePage = ("past".equals(page) || "up".equals(page) || "cur".equals(page)) ? page : "cur";
        String redirect = "/sabhas?page=" + safePage;

        if (!verifyCsrf(req, resp, redirect)) {
            return;
        }

        User user = getCurrentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        Long sabhaId = parseLongOrNull(req.getParameter("sabhaId"));
        if (sabhaId == null) {
            setFlash(req, "Sabha not found.", "error");
            resp.sendRedirect(req.getContextPath() + redirect);
            return;
        }

        try {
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

            HttpSession session = req.getSession(true);
            String token = (String) session.getAttribute(GoogleAuthServlet.CALENDAR_TOKEN_KEY);
            Long expiresAt = (Long) session.getAttribute(GoogleAuthServlet.CALENDAR_TOKEN_EXP_KEY);
            boolean hasValidToken = token != null && !token.isBlank()
                    && (expiresAt == null || System.currentTimeMillis() < expiresAt);

            if (!hasValidToken) {
                resp.sendRedirect(req.getContextPath() + "/auth/google/calendar?sabhaId=" + sabhaId + "&page=" + safePage);
                return;
            }

            GoogleCalendarService.CalendarEventResult res =
                    GoogleCalendarService.createSabhaReminder(token, sabha);

            if (res.authExpired()) {
                session.removeAttribute(GoogleAuthServlet.CALENDAR_TOKEN_KEY);
                session.removeAttribute(GoogleAuthServlet.CALENDAR_TOKEN_EXP_KEY);
                resp.sendRedirect(req.getContextPath() + "/auth/google/calendar?sabhaId=" + sabhaId + "&page=" + safePage);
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
}
