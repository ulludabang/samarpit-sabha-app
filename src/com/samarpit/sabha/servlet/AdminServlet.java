package com.samarpit.sabha.servlet;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.UserDAO;
import com.samarpit.sabha.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;

@WebServlet("/admin")
public class AdminServlet extends BaseServlet {
    private static final Set<String> ALLOWED_RETURN_PATHS =
            Set.of("/sabhas", "/attendance", "/bhulku", "/logs", "/admin", "/profile");
    private final UserDAO userDAO = new UserDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!requireAdmin(req, resp, "/sabhas", "Admin access required.")) {
            return;
        }

        try {
            req.setAttribute("activeTab", "admin");
            req.setAttribute("pendingUsers", userDAO.findPendingRequests());
            req.setAttribute("currentAdmins", userDAO.findApprovedAdmins());
            req.getRequestDispatcher("/WEB-INF/views/admin.jsp").forward(req, resp);
        } catch (SQLException e) {
            throw new ServletException("Failed to load admin management", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String action = req.getParameter("action");
        String returnTo = req.getParameter("returnTo");
        String safeReturn = (returnTo != null && ALLOWED_RETURN_PATHS.contains(returnTo.trim()))
                ? returnTo.trim() : "/sabhas";

        if ("request-admin".equals(action)) {
            if (!verifyCsrf(req, resp, safeReturn)) {
                return;
            }
            handleRequestAdmin(req, resp, safeReturn);
            return;
        }

        if (!verifyCsrf(req, resp, "/admin")) {
            return;
        }
        if (!requireAdmin(req, resp, "/sabhas", "Only admins can perform this action.")) {
            return;
        }

        User actor = getCurrentUser(req);
        String targetEmail = req.getParameter("email");
        if (targetEmail == null || targetEmail.isBlank()) {
            setFlash(req, "Email is required.", "error");
            resp.sendRedirect(req.getContextPath() + "/admin");
            return;
        }
        String emailNorm = targetEmail.toLowerCase().trim();

        try {
            switch (action != null ? action : "") {
                case "approve", "direct-add" -> {
                    userDAO.approveAsAdmin(emailNorm);
                    logDAO.log(actor, "Approved " + emailNorm + " as Admin",
                            "User was granted full administrator permissions.");
                    setFlash(req, "Approved " + emailNorm + " as Admin!", "ok");
                }
                case "dismiss" -> {
                    userDAO.setViewerApproved(emailNorm);
                    logDAO.log(actor, "Dismissed admin request for " + emailNorm, "User remains Viewer.");
                    setFlash(req, "Request dismissed. " + emailNorm + " remains Viewer.", "ok");
                }
                case "revoke" -> {
                    if (emailNorm.equals(DatabaseConfig.getMasterAdminEmail())) {
                        setFlash(req, "Cannot modify Master Admin.", "error");
                    } else if (actor.getEmail().equalsIgnoreCase(emailNorm)) {
                        setFlash(req, "You cannot demote your own account.", "error");
                    } else {
                        userDAO.setViewerApproved(emailNorm);
                        logDAO.log(actor, "Changed " + emailNorm + " to Viewer", "Admin access revoked.");
                        setFlash(req, "Set " + emailNorm + " to Viewer", "ok");
                    }
                }
                default -> {
                    // No-op
                }
            }
        } catch (IllegalArgumentException | SQLException e) {
            setFlash(req, e.getMessage(), "error");
        }

        resp.sendRedirect(req.getContextPath() + "/admin");
    }

    private void handleRequestAdmin(HttpServletRequest req, HttpServletResponse resp, String redirectPath)
            throws IOException {
        User current = getCurrentUser(req);
        if (current == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        if (current.isAdmin()) {
            setFlash(req, "You already have Administrator permissions!", "ok");
            resp.sendRedirect(req.getContextPath() + redirectPath);
            return;
        }

        String note = req.getParameter("note");
        try {
            userDAO.submitAdminRequest(current.getId(), note);
            String detail = (note != null && !note.isBlank())
                    ? "Note: \"" + note.trim() + "\""
                    : "New request submitted by " + current.getName() + " (" + current.getEmail() + ").";
            logDAO.log(current, "Requested Admin Access", detail);
            setFlash(req, "Admin access request sent! Admins have been notified.", "ok");
        } catch (SQLException e) {
            setFlash(req, "Error sending request: " + e.getMessage(), "error");
        }
        resp.sendRedirect(req.getContextPath() + redirectPath);
    }
}
