package com.samarpit.sabha.config;

import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import com.samarpit.sabha.dao.UserDAO;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;

@WebListener
public class AppContextListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        DatabaseConfig.init(sce.getServletContext());
        try {
            SchemaInitializer.ensureTablesExist();
            new UserDAO().ensureMasterAdmin(
                    DatabaseConfig.getMasterAdminEmail(),
                    DatabaseConfig.getMasterAdminDefaultPassword()
            );
            sce.getServletContext().log("[Samarpit] Schema verified and Master Admin ready: "
                    + DatabaseConfig.getMasterAdminEmail());
        } catch (Exception e) {
            sce.getServletContext().log("[Samarpit] Startup DB initialization warning (check MySQL connection): "
                    + e.getMessage(), e);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == cl) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException ignored) {
                }
            }
        }
        AbandonedConnectionCleanupThread.checkedShutdown();
    }
}
