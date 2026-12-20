package com.samarpit.sabha.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Serves public Privacy Policy (/privacy) and Terms of Service (/terms) pages
 * required for Google OAuth App Verification.
 */
@WebServlet(urlPatterns = {"/privacy", "/terms"})
public class LegalServlet extends BaseServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/terms".equals(path)) {
            req.getRequestDispatcher("/WEB-INF/views/terms.jsp").forward(req, resp);
        } else {
            req.getRequestDispatcher("/WEB-INF/views/privacy.jsp").forward(req, resp);
        }
    }
}
