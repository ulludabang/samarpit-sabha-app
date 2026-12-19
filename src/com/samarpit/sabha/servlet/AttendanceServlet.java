package com.samarpit.sabha.servlet;

import com.samarpit.sabha.dao.ActivityLogDAO;
import com.samarpit.sabha.dao.AttendanceDAO;
import com.samarpit.sabha.dao.ChildDAO;
import com.samarpit.sabha.dao.SabhaDAO;
import com.samarpit.sabha.model.Child;
import com.samarpit.sabha.model.Sabha;
import com.samarpit.sabha.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@WebServlet("/attendance")
public class AttendanceServlet extends BaseServlet {
    private final SabhaDAO sabhaDAO = new SabhaDAO();
    private final ChildDAO childDAO = new ChildDAO();
    private final AttendanceDAO attendanceDAO = new AttendanceDAO();
    private final ActivityLogDAO logDAO = new ActivityLogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        try {
            List<Sabha> allSabhas = sabhaDAO.findAllWithCounts();
            Collections.reverse(allSabhas); // Newest first in dropdown
            List<Child> children = childDAO.findAllWithStats(null);

            Sabha selected = null;
            Long requestedId = parseLongOrNull(req.getParameter("sabhaId"));
            if (requestedId != null) {
                for (Sabha s : allSabhas) {
                    if (s.getId() == requestedId) {
                        selected = s;
                        break;
                    }
                }
            }
            if (selected == null && !allSabhas.isEmpty()) {
                LocalDate today = LocalDate.now();
                for (Sabha s : allSabhas) {
                    if (s.getDate() != null && !s.getDate().isAfter(today)) {
                        selected = s;
                        break;
                    }
                }
                if (selected == null) {
                    selected = allSabhas.get(allSabhas.size() - 1);
                }
            }

            Map<Long, Integer> attMap = selected != null
                    ? attendanceDAO.findMapBySabhaId(selected.getId())
                    : Collections.emptyMap();

            int presentCount = 0;
            int absentCount = 0;
            for (Child c : children) {
                Integer v = attMap.get(c.getId());
                if (v != null && v == 1) presentCount++;
                else if (v != null && v == 0) absentCount++;
            }

            req.setAttribute("activeTab", "att");
            req.setAttribute("sabhas", allSabhas);
            req.setAttribute("children", children);
            req.setAttribute("selectedSabha", selected);
            req.setAttribute("attMap", attMap);
            req.setAttribute("presentCount", presentCount);
            req.setAttribute("absentCount", absentCount);
            req.setAttribute("unmarkedCount", children.size() - presentCount - absentCount);
            req.getRequestDispatcher("/WEB-INF/views/attendance.jsp").forward(req, resp);
        } catch (SQLException e) {
            throw new ServletException("Failed to load attendance", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        Long sabhaId = parseLongOrNull(req.getParameter("sabhaId"));
        String redirect = "/attendance" + (sabhaId != null ? "?sabhaId=" + sabhaId : "");

        if (!verifyCsrf(req, resp, redirect)) {
            return;
        }
        if (!requireAdmin(req, resp, redirect, "View-only access: Only admins can mark attendance.")) {
            return;
        }
        if (sabhaId == null) {
            resp.sendRedirect(req.getContextPath() + "/attendance");
            return;
        }

        User actor = getCurrentUser(req);
        String action = req.getParameter("action");

        try {
            Sabha sabha = sabhaDAO.findById(sabhaId);
            if (sabha == null) {
                setFlash(req, "Sabha not found.", "error");
                resp.sendRedirect(req.getContextPath() + "/attendance");
                return;
            }
            if (sabha.isPast()) {
                setFlash(req, "Attendance is locked: Ended or past sabhas cannot be modified.", "error");
                resp.sendRedirect(req.getContextPath() + redirect);
                return;
            }

            if ("mark".equals(action)) {
                Long childId = parseLongOrNull(req.getParameter("childId"));
                Integer status = parseIntOrNull(req.getParameter("status"));
                if (childId != null && status != null && (status == 0 || status == 1)) {
                    Integer current = attendanceDAO.findStatus(sabhaId, childId);
                    Child child = childDAO.findById(childId);
                    String childName = child != null ? child.getName() : "bhulku";
                    String statusLabel;
                    if (current != null && current.equals(status)) {
                        attendanceDAO.deleteEntry(sabhaId, childId);
                        statusLabel = "Unmarked";
                    } else {
                        attendanceDAO.upsert(sabhaId, childId, status);
                        statusLabel = (status == 1) ? "Present" : "Absent";
                    }
                    logDAO.log(actor, "Marked attendance: " + childName + " as " + statusLabel,
                            "Sabha: " + sabha.getTopic());
                }
            } else if ("allPresent".equals(action)) {
                int total = childDAO.countAll();
                attendanceDAO.markAllPresent(sabhaId);
                logDAO.log(actor, "Marked all " + total + " bhulkus present", "Sabha: " + sabha.getTopic());
                setFlash(req, "Marked all present", "ok");
            }
        } catch (SQLException e) {
            setFlash(req, "Database error: " + e.getMessage(), "error");
        }

        resp.sendRedirect(req.getContextPath() + redirect);
    }
}
