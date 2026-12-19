package com.samarpit.sabha.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Domain Models (User, Child, ActivityLog) Unit Tests")
class DomainModelsTest {

    @Test
    void userRoleAndStatusHelpers() {
        User admin = new User();
        admin.setName("Master Admin");
        admin.setEmail("ulludabang@gmail.com");
        admin.setRole("admin");
        admin.setStatus("approved");
        assertTrue(admin.isAdmin());
        assertFalse(admin.isPending());
        assertEquals("M", admin.getInitial());

        User viewer = new User();
        viewer.setName("Karyakar");
        viewer.setEmail("k@example.com");
        viewer.setRole("viewer");
        viewer.setStatus("approved");
        assertFalse(viewer.isAdmin());
        assertFalse(viewer.isPending());

        viewer.setStatus("pending");
        assertFalse(viewer.isAdmin());
        assertTrue(viewer.isPending());
    }

    @Test
    void childAttendancePercentAndCleanTel() {
        Child c = new Child();
        c.setPhone("+91 98765-43210");
        c.setMarkedCount(4);
        c.setPresentCount(3);

        assertEquals(75, c.getAttendancePercent());
        assertEquals("+919876543210", c.getCleanTel());

        c.setMarkedCount(0);
        assertEquals(0, c.getAttendancePercent());
    }

    @Test
    void activityLogDisplayNameFallback() {
        ActivityLog log = new ActivityLog();
        log.setUserEmail("karyakar@gmail.com");
        assertEquals("karyakar", log.getDisplayName());
        assertEquals("K", log.getInitial());

        log.setUserName("Utkarsh");
        assertEquals("Utkarsh", log.getDisplayName());
        assertEquals("U", log.getInitial());
    }
}
