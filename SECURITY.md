# Security Architecture — Defense in Depth (SAMARPIT IRANIWADI)

This application implements a 7-layer Defense-in-Depth security model across edge, transport, identity, code, secrets, storage, and audit monitoring:

1. **Edge & Network Security**
   - `docker/nginx/nginx.conf`: Hides server banner (`server_tokens off`), caps payload size (`1m`), blocks OWASP SQLi/XSS/traversal/scanner patterns (`403`), and enforces per-IP rate limiting (`429`).
   - `RateLimitFilter`: Application-level per-IP rate limiting (`25/min` auth POSTs, `120/min` mutations) backed by Redis when configured.
   - Railway deploys MySQL on an internal private network (zero public database IP required).

2. **Transport & Encryption in Transit**
   - HTTPS terminated at Railway Edge with Tomcat `RemoteIpValve` (`X-Forwarded-Proto`).
   - `Strict-Transport-Security: max-age=31536000; includeSubDomains` (HSTS) enforced on HTTPS.
   - Encrypted MySQL connections (`sslMode=REQUIRED/PREFERRED`).

3. **Identity, Auth & Access Control**
   - Google OAuth 2.0 (verified email check + constant-time `state` verification + incremental Calendar scope).
   - Salted `jBCrypt` (cost factor 12) password hashing (`PasswordUtil`).
   - Session fixation protection (`req.changeSessionId()`), `HttpOnly`, `SameSite=Lax`, 120-minute session timeout.
   - Synchronizer-token CSRF protection (`CsrfUtil`) on every `POST` endpoint.
   - Server-side Admin/Viewer RBAC refreshed from MySQL on every request (`AuthFilter`), manual viewer admin requests, and Sabha-only log visibility for viewers.
   - Brute-force lockout (`SecurityGuard`): locks `(email, IP)` for 15 minutes after 5 consecutive failed logins.

4. **Application & Shift-Left CI Security**
   - 100% parameterized JDBC `PreparedStatement` queries (zero SQL injection).
   - JSTL `<c:out>` escaping across all JSP views + strict `Content-Security-Policy` (`script-src 'self'`, `frame-ancestors 'none'`, `form-action 'self'`, `object-src 'none'`).
   - Redirect target whitelisting on `AdminServlet` and `SabhaServlet`.
   - GitHub Actions workflow (`ci/github-security-ci.yml (copy to .github/workflows/security-ci.yml to activate in GitHub Actions)`) running JDK 17 build, **Gitleaks** secret scanning, **Semgrep** SAST (`p/java`, `p/owasp-top-ten`), and **Trivy** container/SCA CVE scanning.

5. **Secrets & Key Management**
   - Zero secrets committed to Git (`webapp/WEB-INF/db.local.properties` excluded via `.gitignore` and `.dockerignore`).
   - Runtime credentials injected via environment variables (`DB_PASS`, `GOOGLE_CLIENT_SECRET`, `PII_ENCRYPTION_KEY`, `MASTER_ADMIN_PASSWORD`).

6. **Data at Rest**
   - Application-layer **AES-256-GCM** field-level encryption (`FieldCryptoUtil`) with unique 96-bit random IV per write for Bhulku PII (`phone`, `address`) before storing in MySQL (`enc:v1:...`).

7. **Runtime Monitoring & Security Audit Logging**
   - Structured JSON SIEM logs (`{"siem":"samarpit-security", ...}`) emitted on failed logins, account lockouts, CSRF rejections, and rate-limit violations, forwarded asynchronously to RabbitMQ (`security.*`) and surfaced to Admins in `activity_logs`.
