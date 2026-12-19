# SAMARPIT IRANIWADI — Sabha & Bhulku Register (Java / Jakarta EE Stack)

A full-stack web application for managing Bhulku (children) directory, Sabha schedules, attendance records, role-based administrator approvals, and rolling 24-hour activity audit logs.

## Tech Stack

| Technology | Purpose |
| --- | --- |
| Java JDK 17+ | Backend programming |
| Apache Tomcat 10.1 | Application server (Jakarta EE 10 / Servlet 6.0) |
| Jakarta Servlets / JSP | Server-side MVC controllers & views |
| JDBC (`mysql-connector-j`) | Database connectivity with prepared statements |
| MySQL 8.0 | Relational database management |
| BCrypt (`jBCrypt`) | Password hashing and verification |
| JSTL 3.0 (`jakarta.tags.*`) | JSP tag library with XSS-safe `<c:out>` escaping |
| HTML5 / CSS3 / JavaScript | Responsive UI, dark mode, native `<dialog>` forms |
| Apache Ant 1.10+ | Build, dependency fetch, WAR packaging & deployment |
| Git & GitHub | Version control |
| Docker & Docker Compose | Multi-stage Tomcat 10.1 + MySQL 8.0 containerisation |

## Project Structure

```text
samarpit-sabha-app/
├── build.xml                  # Apache Ant build (download-deps, compile, war, deploy, clean)
├── build.properties           # Configurable Tomcat path & Java release target
├── Dockerfile                 # Multi-stage JDK 17 + Ant -> Tomcat 10.1 image
├── docker-compose.yml         # Tomcat 10.1 app + MySQL 8.0 database
├── db/
│   └── schema.sql             # MySQL 8.0 schema + Master Admin seed
├── src/com/samarpit/sabha/
│   ├── config/                # DatabaseConfig, AppContextListener
│   ├── model/                 # User, Child, Sabha, ActivityLog
│   ├── dao/                   # Pure JDBC DAOs (UserDAO, ChildDAO, SabhaDAO, AttendanceDAO, ActivityLogDAO)
│   ├── util/                  # PasswordUtil (jBCrypt), CsrfUtil, TimeUtil
│   ├── filter/                # CharacterEncodingFilter, AuthFilter
│   └── servlet/               # AuthServlet, SabhaServlet, AttendanceServlet, BhulkuServlet, LogsServlet, AdminServlet
└── webapp/
    ├── WEB-INF/
    │   ├── web.xml            # Servlet 6.0 descriptor
    │   ├── db.properties      # Default JDBC properties (env vars override)
    │   └── views/             # JSP + JSTL templates
    └── assets/                # CSS3, JS, icons
```

## Deploy Live Free (Render + Aiven MySQL 8.0)

This repository includes a `render.yaml` Blueprint and production `Dockerfile` (auto-configures Render's `$PORT`, HTTPS proxy headers, and auto-creates all MySQL 8.0 tables + Master Admin on startup).

1. **Create a free MySQL 8.0 database** on [Aiven](https://console.aiven.io/) (Free MySQL plan) or [TiDB Cloud](https://tidbcloud.com/). Note your `Host`, `Port`, `Database name`, `User`, and `Password`.
2. **Deploy on [Render](https://dashboard.render.com/)**:
   - Click **New + → Blueprint** (or **Web Service**) and select `ulludabang/samarpit-sabha-app` on branch `java-jakarta-stack`.
   - Enter the prompted environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASS`, `MASTER_ADMIN_PASSWORD`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`).
   - Click **Apply / Create Web Service** — Render builds the Docker image and publishes your live HTTPS URL (e.g. `https://samarpit-sabha-app.onrender.com`).
3. **Add your live Render URL to Google OAuth**:
   - In Google Cloud Console → Credentials → your OAuth 2.0 Client, add:
     `https://<your-render-app>.onrender.com/auth/google/callback`

## Quick Start — Docker (Local)

```bash
docker compose up --build
```

Open `http://localhost:8080/`.

Default Master Admin credentials (override via `MASTER_ADMIN_EMAIL` / `MASTER_ADMIN_PASSWORD` in `docker-compose.yml`):
- **Email:** `ulludabang@gmail.com`
- **Password:** `Admin@123`

## Quick Start — Local (Apache Ant + Tomcat 10.1 + MySQL 8.0)

1. **Initialize MySQL 8.0 database:**
   ```bash
   mysql -u root -p < db/schema.sql
   ```
2. **Configure local MySQL credentials:**
   Set environment variables `DB_URL`, `DB_USER`, `DB_PASS` **or** create `webapp/WEB-INF/db.local.properties` (git-ignored):
   ```properties
   db.user=root
   db.password=YOUR_MYSQL_PASSWORD
   ```
3. **Fetch JARs, compile, build WAR, and deploy to Tomcat 10.1:**
   ```bash
   ant download-deps deploy
   ```
4. **Start Tomcat 10.1** (`%CATALINA_HOME%\bin\startup.bat`) and open:
   `http://localhost:8080/samarpit-sabha/`

## Enabling Google Sign-In (OAuth 2.0)

1. In [Google Cloud Console](https://console.cloud.google.com/apis/credentials), create an **OAuth 2.0 Client ID** (Web application).
2. Add the Authorized Redirect URI:
   - Local Tomcat: `http://localhost:8080/samarpit-sabha/auth/google/callback`
   - Docker: `http://localhost:8080/auth/google/callback`
3. Provide your credentials via environment variables (`GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`) or in git-ignored `webapp/WEB-INF/db.local.properties`:
   ```properties
   google.client.id=YOUR_CLIENT_ID.apps.googleusercontent.com
   google.client.secret=YOUR_CLIENT_SECRET
   ```
4. Redeploy (`ant deploy`) or restart Docker Compose (`docker compose up --build`).
