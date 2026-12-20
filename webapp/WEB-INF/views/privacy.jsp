<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="dark">
  <meta name="theme-color" content="#0a0d14">
  <title>Privacy Policy — SAMARPIT IRANIWADI</title>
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
          <h1 class="page-title">Privacy Policy</h1>
          <p class="page-sub">SAMARPIT IRANIWADI — Sabha &amp; Bhulku Register · Last updated December 20, 2026</p>
        </div>
        <a href="${pageContext.request.contextPath}/${empty currentUser ? 'login' : 'sabhas'}" class="btn ghost sm">← Back to App</a>
      </div>

      <article class="card" style="padding: 26px 28px; gap: 18px; line-height: 1.65;">
        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">1. Who We Are</h2>
          <p class="meta" style="color: var(--ink);">
            <strong>SAMARPIT IRANIWADI — Sabha &amp; Bhulku Register</strong> is a community web application built for mandal coordinators and members to view weekly sabha schedules, track attendance, maintain the Bhulku directory, and optionally receive automatic sabha reminders in Google Calendar.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">2. Information We Collect</h2>
          <ul class="meta" style="color: var(--ink); padding-left: 20px; margin: 0; display: flex; flex-direction: column; gap: 6px;">
            <li><strong>Account Information:</strong> When you sign in with Google or register by email, we store your name, email address, and Google profile photo URL to identify your account and role (Viewer or Admin).</li>
            <li><strong>Optional Google Calendar Access:</strong> Only if you explicitly click <em>Connect Google Calendar</em>, we request the <code>https://www.googleapis.com/auth/calendar.events</code> permission and store an encrypted OAuth refresh token so upcoming sabhas can be synced automatically.</li>
            <li><strong>Community Register Data:</strong> Sabha schedules, attendance records, and Bhulku directory entries entered by authorized mandal administrators.</li>
          </ul>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">3. How We Use Google Calendar Data (Limited Use Disclosure)</h2>
          <p class="meta" style="color: var(--ink); margin: 0 0 10px;">
            When you connect Google Calendar, SAMARPIT IRANIWADI uses the Google Calendar API strictly to:
          </p>
          <ul class="meta" style="color: var(--ink); padding-left: 20px; margin: 0 0 10px; display: flex; flex-direction: column; gap: 6px;">
            <li>Create calendar events on your primary Google Calendar for scheduled SAMARPIT IRANIWADI sabhas (with 1-hour popup and 24-hour email reminders).</li>
            <li>Update or remove only those SAMARPIT IRANIWADI sabha events if an administrator changes or deletes a sabha.</li>
          </ul>
          <p class="meta" style="color: var(--ink); margin: 0;">
            We <strong>never</strong> read, list, modify, or delete your other personal calendar events, we <strong>never</strong> sell or share Google user data with third parties, and we <strong>never</strong> use Google Workspace API data for advertising or to train generalized AI/ML models. Our use and transfer of information received from Google APIs adheres to the
            <a href="https://developers.google.com/terms/api-services-user-data-policy" target="_blank" rel="noopener" style="color: #ff9c47;">Google API Services User Data Policy</a>, including the Limited Use requirements.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">4. Data Protection &amp; Storage</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            All traffic is encrypted over HTTPS/TLS. Passwords are hashed using jBCrypt, and stored Google OAuth refresh tokens and sensitive contact fields are encrypted at rest using AES-256-GCM authenticated encryption.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">5. Revoking Access &amp; Data Deletion</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            You can disconnect Google Calendar sync at any time from your Personal Dashboard (<code>/profile</code> → <em>Disconnect</em>), which immediately deletes your stored refresh token from our database. You can also revoke permissions directly in your
            <a href="https://myaccount.google.com/permissions" target="_blank" rel="noopener" style="color: #ff9c47;">Google Account Permissions</a>.
            To request complete account deletion, email <a href="mailto:ulludabang@gmail.com" style="color: #ff9c47;">ulludabang@gmail.com</a>.
          </p>
        </section>

        <section>
          <h2 style="font-size: 18px; margin: 0 0 8px;">6. Contact</h2>
          <p class="meta" style="color: var(--ink); margin: 0;">
            Questions about this Privacy Policy? Contact the developer at <a href="mailto:ulludabang@gmail.com" style="color: #ff9c47;">ulludabang@gmail.com</a>.
            Also see our <a href="${pageContext.request.contextPath}/terms" style="color: #ff9c47;">Terms of Service</a>.
          </p>
        </section>
      </article>
    </main>
  </div>

  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
