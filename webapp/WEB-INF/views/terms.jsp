<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="dark">
  <meta name="theme-color" content="#0a0d14">
  <title>Terms of Service — SAMARPIT IRANIWADI</title>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700&family=Space+Grotesk:wght@600;700&display=swap">
  <link rel="icon" href="${pageContext.request.contextPath}/assets/img/icon-192.png">
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/styles.css?v=20261220b">
</head>
<body>
  <%@ include file="/WEB-INF/views/fragments/header.jspf" %>

  <div class="wrap">
    <main style="max-width: 820px; margin: 0 auto;">
      <div class="page-head">
        <div>
          <h1 class="page-title">Terms of Service</h1>
          <p class="page-sub">SAMARPIT IRANIWADI — Sabha &amp; Bhulku Register · Last updated December 20, 2026</p>
        </div>
        <a href="${pageContext.request.contextPath}/${empty currentUser ? 'login' : 'sabhas'}" class="btn ghost sm">← Back to App</a>
      </div>

      <article class="card" style="padding: 26px 28px; gap: 18px; line-height: 1.65;">
        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">1. Acceptance of Terms</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            By accessing or using <strong>SAMARPIT IRANIWADI — Sabha &amp; Bhulku Register</strong>, you agree to these Terms of Service and our <a href="${pageContext.request.contextPath}/privacy" style="color: #ff9c47;">Privacy Policy</a>.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">2. Intended Community Use</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            This service is provided strictly for members and volunteer coordinators of SAMARPIT IRANIWADI to manage weekly sabha schedules, record attendance, view Bhulku records, and sync optional Google Calendar reminders.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">3. Roles &amp; Responsible Conduct</h2>
          <ul class="meta" style="color: var(--ink); padding-left: 20px; margin: 0; display: flex; flex-direction: column; gap: 6px;">
            <li><strong>Viewers</strong> have read-only access to schedules, records, and personal calendar sync controls.</li>
            <li><strong>Administrators</strong> are responsible for keeping sabha schedules, attendance, and member data accurate and confidential.</li>
            <li>You agree not to misuse member contact details, attempt unauthorized access, or disrupt the service.</li>
          </ul>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">4. Optional Google Calendar Integration</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            Connecting Google Calendar is completely optional. You may disconnect it at any time from your dashboard (<code>/profile</code>) or via your Google Account settings.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">5. Disclaimer &amp; Contact</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            The service is provided on an "as is" basis for community coordination. For support, access issues, or account removal, contact <a href="mailto:ulludabang@gmail.com" style="color: #ff9c47;">ulludabang@gmail.com</a>.
          </p>
        </section>
      </article>
    </main>
  </div>

  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
