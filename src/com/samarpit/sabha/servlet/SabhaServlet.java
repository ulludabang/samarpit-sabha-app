package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.CalendarReminderDAO;
import com.samarpit.sabha.dao.ChildDAO;
import com.samarpit.sabha.dao.SabhaDAO;
import com.samarpit.sabha.infra.EventBusClient;
import com.samarpit.sabha.infra.S3StorageService;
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
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@WebServlet("/sabhas")
public class SabhaServlet extends BaseServlet {
    private final SabhaDAO sabhaDAO = new SabhaDAO();
    private final ChildDAO childDAO = new ChildDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();
    private final CalendarReminderDAO reminderDAO = new CalendarReminderDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String page = req.getParameter("page");
        if (!"past".equals(page) && !"up".equals(page) && !"cur".equals(page)) {
            page = "cur";
        }

        try {
            List<Sabha> all = sabhaDAO.findAllWithCounts();
            List<Sabha> past = new ArrayList<>();
            List<Sabha> active = new ArrayList<>();

            for (Sabha s : all) {
                if (s.isPast()) {
                    past.add(s);
                } else {
                    active.add(s);
                }
            }
            Collections.reverse(past);

            Sabha currentSabha = active.isEmpty() ? null : active.remove(0);
            List<Sabha> upcoming = active;

            User currentUser = getCurrentUser(req);
            Map<Long, String> reminderLinks = currentUser != null
                    ? reminderDAO.findLinksByUserId(currentUser.getId())
                    : Collections.emptyMap();

            // Silent automatic catch-up for any connected user missing an active Sabha event
            if (currentUser != null && currentUser.isCalendarSyncEnabled()) {
                List<Sabha> allActive = new ArrayList<>();
                if (currentSabha != null) allActive.add(currentSabha);
                allActive.addAll(upcoming);
                GoogleCalendarService.ensureUserSyncedAsync(currentUser, allActive, reminderLinks);
            }

            req.setAttribute("activeTab", "sabha");
            req.setAttribute("sabhaPage", page);
            req.setAttribute("pastSabhas", past);
            req.setAttribute("upcomingSabhas", upcoming);
            req.setAttribute("currentSabha", currentSabha);
            req.setAttribute("reminderLinks", reminderLinks);
            req.setAttribute("totalChildren", childDAO.countAll());
            req.setAttribute("bhulkuNames", childDAO.findAllNames());
            req.setAttribute("todayIso", LocalDate.now().toString());
            req.getRequestDispatcher("/WEB-INF/views/sabhas.jsp").forward(req, resp);
        } catch (SQLException e) {
            throw new ServletException("Failed to load sabhas", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String returnPage = req.getParameter("page");
        String safePage = ("past".equals(returnPage) || "up".equals(returnPage) || "cur".equals(returnPage))
                ? returnPage : "cur";
        String redirect = "/sabhas?page=" + safePage;

        if (!verifyCsrf(req, resp, redirect)) {
            return;
        }
        if (!requireAdmin(req, resp, redirect, "Permission denied: Admin access required to modify sabhas.")) {
            return;
        }

        User actor = getCurrentUser(req);
        String action = req.getParameter("action");

        try {
            if ("save".equals(action)) {
                handleSave(req, resp, actor, redirect);
            } else if ("end".equals(action)) {
                handleEnd(req, resp, actor);
            } else if ("delete".equals(action)) {
                handleDelete(req, resp, actor, redirect);
            } else {
                resp.sendRedirect(req.getContextPath() + redirect);
            }
        } catch (SQLException e) {
            setFlash(req, "Database error: " + e.getMessage(), "error");
            resp.sendRedirect(req.getContextPath() + redirect);
        }
    }

    private void handleSave(HttpServletRequest req, HttpServletResponse resp, User actor, String redirect)
            throws SQLException, IOException {
        Long id = parseLongOrNull(req.getParameter("id"));
        String dateStr = req.getParameter("date");
        String timeStr = req.getParameter("time");
        String topic = req.getParameter("topic");
        String host = req.getParameter("host");
        String recap = req.getParameter("recap");

        if (dateStr == null || dateStr.isBlank() || topic == null || topic.isBlank()) {
            setFlash(req, "Date and Topic are required.", "error");
            resp.sendRedirect(req.getContextPath() + redirect);
            return;
        }

        LocalDate date;
        try {
            date = LocalDate.parse(dateStr.trim());
        } catch (DateTimeParseException e) {
            setFlash(req, "Invalid date format.", "error");
            resp.sendRedirect(req.getContextPath() + redirect);
            return;
        }

        LocalTime time = null;
        if (timeStr != null && !timeStr.isBlank()) {
            try {
                time = LocalTime.parse(timeStr.trim());
            } catch (DateTimeParseException e) {
                setFlash(req, "Invalid time format.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }
        }

        Sabha s = new Sabha();
        s.setDate(date);
        s.setTime(time);
        s.setTopic(topic.trim());
        s.setHost(host);
        s.setRecap(recap);

        String timeLabel = s.getFormattedTime().isEmpty() ? "" : ", Time: " + s.getFormattedTime();

        if (id != null) {
            Sabha existing = sabhaDAO.findById(id);
            if (existing == null) {
                setFlash(req, "Sabha not found.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }
            if (existing.isPast()) {
                setFlash(req, "Past sabhas cannot be edited. They can only be deleted.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }
            s.setId(id);
            sabhaDAO.update(s);
            S3StorageService.uploadTextAsync("sabhas/sabha-" + s.getId() + ".ics",
                    "text/calendar; charset=UTF-8", GoogleCalendarService.buildIcsContent(s));
            GoogleCalendarService.syncSabhaToSubscribersAsync(s);
            EventBusClient.publishAsync("sabha.updated", actor.getEmail(), s.getTopic());
            logDAO.log(actor, "Updated sabha: '" + s.getTopic() + "'", "Date: " + s.getDateIso() + timeLabel);
            setFlash(req, "Sabha updated", "ok");
        } else {
            sabhaDAO.create(s);
            S3StorageService.uploadTextAsync("sabhas/sabha-" + s.getId() + ".ics",
                    "text/calendar; charset=UTF-8", GoogleCalendarService.buildIcsContent(s));
            GoogleCalendarService.syncSabhaToSubscribersAsync(s);
            EventBusClient.publishAsync("sabha.created", actor.getEmail(), s.getTopic());
            String vakta = (host != null && !host.isBlank()) ? host.trim() : "Not assigned";
            logDAO.log(actor, "Created new sabha: '" + s.getTopic() + "'",
                    "Date: " + s.getDateIso() + timeLabel + ", Vakta: " + vakta);
            setFlash(req, "Sabha added", "ok");
        }
        resp.sendRedirect(req.getContextPath() + redirect);
    }

    private void handleEnd(HttpServletRequest req, HttpServletResponse resp, User actor)
            throws SQLException, IOException {
        Long id = parseLongOrNull(req.getParameter("id"));
        if (id != null) {
            Sabha s = sabhaDAO.findById(id);
            if (s != null) {
                sabhaDAO.endSabha(id);
                EventBusClient.publishAsync("sabha.ended", actor.getEmail(), s.getTopic());
                logDAO.log(actor, "Ended sabha: '" + s.getTopic() + "'",
                        "Sabha marked as completed and moved to Past Sabhas.");
                setFlash(req, "Sabha ended and moved to Past Sabhas", "ok");
                resp.sendRedirect(req.getContextPath() + "/sabhas?page=past");
                return;
            }
        }
        resp.sendRedirect(req.getContextPath() + "/sabhas");
    }

    private void handleDelete(HttpServletRequest req, HttpServletResponse resp, User actor, String redirect)
            throws SQLException, IOException {
        Long id = parseLongOrNull(req.getParameter("id"));
        if (id != null) {
            Sabha s = sabhaDAO.findById(id);
            String topic = s != null ? s.getTopic() : "sabha";
            Map<Long, String> syncedEvents = reminderDAO.findEventIdsBySabhaId(id);
            sabhaDAO.delete(id);
            GoogleCalendarService.deleteSabhaForSubscribersAsync(syncedEvents);
            logDAO.log(actor, "Deleted sabha: '" + topic + "'", "");
            setFlash(req, "Sabha deleted", "ok");
        }
        resp.sendRedirect(req.getContextPath() + redirect);
    }
}
