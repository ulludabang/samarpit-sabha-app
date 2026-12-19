package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.model.ActivityLog;
import com.samarpit.sabha.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

@WebServlet("/logs")
public class LogsServlet extends BaseServlet {
    private final ActivityLogDAO logDAO = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User current = getCurrentUser(req);
        boolean isAdmin = current != null && current.isAdmin();
        try {
            List<ActivityLog> logs = isAdmin ? logDAO.findRecent24h() : logDAO.findRecentSabhaUpdates24h();
            req.setAttribute("activeTab", "logs");
            req.setAttribute("activityLogs", logs);
            req.getRequestDispatcher("/WEB-INF/views/logs.jsp").forward(req, resp);
        } catch (SQLException e) {
            throw new ServletException("Failed to load activity logs", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!verifyCsrf(req, resp, "/logs")) {
            return;
        }
        if (!requireAdmin(req, resp, "/logs", "Permission denied: Only admins can clear logs.")) {
            return;
        }

        if ("clear".equals(req.getParameter("action"))) {
            try {
                logDAO.clearAll();
                setFlash(req, "All activity logs have been emptied", "ok");
            } catch (SQLException e) {
                setFlash(req, "Database error: " + e.getMessage(), "error");
            }
        }
        resp.sendRedirect(req.getContextPath() + "/logs");
    }
}
