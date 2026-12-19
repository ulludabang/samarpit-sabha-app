package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.ChildDAO;
import com.samarpit.sabha.infra.EventBusClient;
import com.samarpit.sabha.infra.SearchIndexClient;
import com.samarpit.sabha.model.Child;
import com.samarpit.sabha.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

@WebServlet("/bhulku")
public class BhulkuServlet extends BaseServlet {
    private final ChildDAO childDAO = new ChildDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String q = req.getParameter("q");
        try {
            List<Child> children;
            if (q != null && !q.isBlank() && SearchIndexClient.isEnabled()) {
                List<Long> matchedIds = SearchIndexClient.searchChildIds(q);
                children = (matchedIds != null)
                        ? childDAO.findByIdsWithStats(matchedIds)
                        : childDAO.findAllWithStats(q);
            } else {
                children = childDAO.findAllWithStats(q);
            }
            int totalChildren = childDAO.countAll();

            req.setAttribute("activeTab", "kids");
            req.setAttribute("children", children);
            req.setAttribute("totalChildren", totalChildren);
            req.setAttribute("searchQuery", q != null ? q : "");
            req.getRequestDispatcher("/WEB-INF/views/bhulku.jsp").forward(req, resp);
        } catch (SQLException e) {
            throw new ServletException("Failed to load bhulku directory", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!verifyCsrf(req, resp, "/bhulku")) {
            return;
        }
        if (!requireAdmin(req, resp, "/bhulku", "Permission denied: Admin access required to add or edit bhulku.")) {
            return;
        }

        User actor = getCurrentUser(req);
        String action = req.getParameter("action");

        try {
            if ("save".equals(action)) {
                handleSave(req, resp, actor);
            } else if ("delete".equals(action)) {
                handleDelete(req, resp, actor);
            } else {
                resp.sendRedirect(req.getContextPath() + "/bhulku");
            }
        } catch (SQLException e) {
            setFlash(req, "Database error: " + e.getMessage(), "error");
            resp.sendRedirect(req.getContextPath() + "/bhulku");
        }
    }

    private void handleSave(HttpServletRequest req, HttpServletResponse resp, User actor)
            throws SQLException, IOException {
        Long id = parseLongOrNull(req.getParameter("id"));
        String name = req.getParameter("name");
        if (name == null || name.isBlank()) {
            setFlash(req, "Bhulku name is required.", "error");
            resp.sendRedirect(req.getContextPath() + "/bhulku");
            return;
        }

        Integer age = parseIntOrNull(req.getParameter("age"));
        if (age != null && (age < 1 || age > 25)) {
            setFlash(req, "Age must be between 1 and 25.", "error");
            resp.sendRedirect(req.getContextPath() + "/bhulku");
            return;
        }

        Child c = new Child();
        c.setName(name.trim());
        c.setCls(req.getParameter("cls"));
        c.setAge(age);
        c.setHobby(req.getParameter("hobby"));
        c.setPhone(req.getParameter("phone"));
        c.setAddress(req.getParameter("address"));
        c.setFood(req.getParameter("food"));

        String clsDetail = "Class: " + ((c.getCls() != null && !c.getCls().isBlank()) ? c.getCls().trim() : "N/A");

        if (id != null) {
            c.setId(id);
            childDAO.update(c);
            SearchIndexClient.indexChildAsync(c);
            EventBusClient.publishAsync("bhulku.updated", actor.getEmail(), c.getName());
            logDAO.log(actor, "Updated bhulku record: '" + c.getName() + "'", clsDetail);
            setFlash(req, "Bhulku updated", "ok");
        } else {
            childDAO.create(c);
            SearchIndexClient.indexChildAsync(c);
            EventBusClient.publishAsync("bhulku.created", actor.getEmail(), c.getName());
            logDAO.log(actor, "Added new bhulku: '" + c.getName() + "'", clsDetail);
            setFlash(req, "Bhulku added", "ok");
        }
        resp.sendRedirect(req.getContextPath() + "/bhulku");
    }

    private void handleDelete(HttpServletRequest req, HttpServletResponse resp, User actor)
            throws SQLException, IOException {
        Long id = parseLongOrNull(req.getParameter("id"));
        if (id != null) {
            Child existing = childDAO.findById(id);
            String childName = existing != null ? existing.getName() : "bhulku";
            childDAO.delete(id);
            SearchIndexClient.deleteChildAsync(id);
            EventBusClient.publishAsync("bhulku.deleted", actor.getEmail(), childName);
            logDAO.log(actor, "Deleted bhulku: '" + childName + "'", "");
            setFlash(req, "Bhulku removed", "ok");
        }
        resp.sendRedirect(req.getContextPath() + "/bhulku");
    }
}
