package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.CalendarReminderDAO;
import com.samarpit.sabha.dao.ChildDAO;
import com.samarpit.sabha.dao.SabhaDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.ActivityLog;
import com.samarpit.sabha.model.Sabha;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.GoogleCalendarService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Personal dashboard for every signed-in viewer & admin (/profile).
 * Accessed by clicking the user profile pill in the header or mobile bar.
 */
@WebServlet("/profile")
public class ProfileServlet extends BaseServlet {
    private final SabhaDAO sabhaDAO = new SabhaDAO();
    private final ChildDAO childDAO = new ChildDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();
    private final CalendarReminderDAO reminderDAO = new CalendarReminderDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User user = getCurrentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        try {
            List<Sabha> allSabhas = sabhaDAO.findAllWithCounts();
            List<Sabha> activeSabhas = new ArrayList<>();
            List<Sabha> pastSabhas = new ArrayList<>();
            for (Sabha s : allSabhas) {
                if (s.isPast()) {
                    pastSabhas.add(s);
                } else {
                    activeSabhas.add(s);
                }
            }
            Collections.reverse(pastSabhas);

            Sabha nextSabha = activeSabhas.isEmpty() ? null : activeSabhas.get(0);
            String nextSabhaCountdown = computeCountdown(nextSabha);

            Map<Long, String> reminderLinks = reminderDAO.findLinksByUserId(user.getId());
            if (user.isCalendarSyncEnabled() && !activeSabhas.isEmpty()) {
                GoogleCalendarService.ensureUserSyncedAsync(user, activeSabhas, reminderLinks);
            }
            int activeSyncedCount = 0;
            for (Sabha s : activeSabhas) {
                if (reminderLinks.containsKey(s.getId())) {
                    activeSyncedCount++;
                }
            }

            List<ActivityLog> allUpdates = logDAO.findRecentSabhaUpdates24h();
            List<ActivityLog> recentUpdates = allUpdates.size() > 6
                    ? allUpdates.subList(0, 6)
                    : allUpdates;

            req.setAttribute("activeTab", "profile");
            req.setAttribute("activeSabhas", activeSabhas);
            req.setAttribute("pastSabhaCount", pastSabhas.size());
            req.setAttribute("nextSabha", nextSabha);
            req.setAttribute("nextSabhaCountdown", nextSabhaCountdown);
            req.setAttribute("reminderLinks", reminderLinks);
            req.setAttribute("activeSyncedCount", activeSyncedCount);
            req.setAttribute("totalSyncedCount", reminderLinks.size());
            req.setAttribute("totalChildren", childDAO.countAll());
            req.setAttribute("recentUpdates", recentUpdates);
            req.getRequestDispatcher("/WEB-INF/views/profile.jsp").forward(req, resp);
        } catch (SQLException e) {
            throw new ServletException("Failed to load personal dashboard", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!verifyCsrf(req, resp, "/profile")) {
            return;
        }

        User user = getCurrentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String action = req.getParameter("action");
        if ("update-name".equals(action)) {
            String rawName = req.getParameter("name");
            String trimmed = rawName != null ? rawName.trim() : "";
            if (trimmed.length() < 2 || trimmed.length() > 80) {
                setFlash(req, "Display name must be between 2 and 80 characters.", "error");
                resp.sendRedirect(req.getContextPath() + "/profile");
                return;
            }
            try {
                userDAO.updateDisplayName(user.getId(), trimmed);
                setFlash(req, "Display name updated to " + trimmed + "!", "ok");
            } catch (SQLException e) {
                setFlash(req, "Could not update display name: " + e.getMessage(), "error");
            }
        }
        resp.sendRedirect(req.getContextPath() + "/profile");
    }

    private String computeCountdown(Sabha nextSabha) {
        if (nextSabha == null || nextSabha.getDate() == null) {
            return "None set";
        }
        long days = ChronoUnit.DAYS.between(LocalDate.now(), nextSabha.getDate());
        if (days <= 0) {
            return "Today";
        }
        if (days == 1) {
            return "Tomorrow";
        }
        return "In " + days + " days";
    }
}
