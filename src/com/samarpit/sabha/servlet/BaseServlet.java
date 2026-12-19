package com.samarpit.sabha.servlet;

import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.CsrfUtil;
import com.samarpit.sabha.util.SecurityGuard;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

public abstract class BaseServlet extends HttpServlet {

    protected User getCurrentUser(HttpServletRequest req) {
        return (User) req.getAttribute("currentUser");
    }

    protected void setFlash(HttpServletRequest req, String msg, String type) {
        HttpSession session = req.getSession(true);
        session.setAttribute("flashMsg", msg);
        session.setAttribute("flashType", type);
    }

    protected boolean verifyCsrf(HttpServletRequest req, HttpServletResponse resp, String redirectPath)
            throws IOException {
        if (!CsrfUtil.isValid(req)) {
            User u = getCurrentUser(req);
            SecurityGuard.logSecurityEvent("csrf_rejected",
                    u != null ? u.getEmail() : "anonymous",
                    req.getRemoteAddr(),
                    "POST " + req.getRequestURI());
            setFlash(req, "Invalid or expired form token. Please try again.", "error");
            resp.sendRedirect(req.getContextPath() + redirectPath);
            return false;
        }
        return true;
    }

    protected boolean requireAdmin(HttpServletRequest req, HttpServletResponse resp, String redirectPath, String deniedMsg)
            throws IOException {
        User u = getCurrentUser(req);
        if (u == null || !u.isAdmin()) {
            setFlash(req, deniedMsg, "error");
            resp.sendRedirect(req.getContextPath() + redirectPath);
            return false;
        }
        return true;
    }

    protected Long parseLongOrNull(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    protected Integer parseIntOrNull(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
