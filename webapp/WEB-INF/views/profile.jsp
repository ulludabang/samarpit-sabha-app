<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="dark">
  <meta name="theme-color" content="#0a0d14">
  <title>My Dashboard — SAMARPIT IRANIWADI</title>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700&family=Space+Grotesk:wght@600;700&display=swap">
  <link rel="icon" href="${pageContext.request.contextPath}/assets/img/icon-192.png">
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/styles.css?v=20261220">
</head>
<body>
  <%@ include file="/WEB-INF/views/fragments/header.jspf" %>

  <div class="wrap">
    <main>
      <!-- Personal Hero Profile Card -->
      <section class="profile-hero" aria-label="User Profile Overview">
        <div class="profile-identity">
          <c:choose>
            <c:when test="${not empty currentUser.avatarUrl}">
              <img src="<c:out value='${currentUser.avatarUrl}'/>" alt="<c:out value='${currentUser.name}'/>" class="profile-avatar-lg" referrerpolicy="no-referrer">
            </c:when>
            <c:otherwise>
              <div class="profile-avatar-lg initial"><c:out value="${currentUser.initial}"/></div>
            </c:otherwise>
          </c:choose>

          <div class="profile-identity-text">
            <div class="profile-name-row">
              <h1 class="profile-name"><c:out value="${currentUser.name}"/></h1>
              <span class="badge-role ${currentUser.admin ? 'admin' : 'viewer'}">
                ${currentUser.admin ? 'Admin' : 'Viewer'}
              </span>
              <c:if test="${currentUser.calendarSyncEnabled}">
                <span class="chip ok">✓ Calendar Sync On</span>
              </c:if>
            </div>
            <p class="profile-email"><c:out value="${currentUser.email}"/></p>
            <div class="profile-meta-pills">
              <span class="profile-meta-pill">🗓️ Joined <c:out value="${currentUser.joinedFormatted}"/></span>
              <c:if test="${currentUser.googleLinked}">
                <span class="profile-meta-pill">🔐 Google Account Linked</span>
              </c:if>
              <c:if test="${currentUser.pending}">
                <span class="profile-meta-pill pending">⏳ Admin Request Pending</span>
              </c:if>
            </div>
          </div>
        </div>

        <div class="profile-hero-actions">
          <button type="button" class="btn ghost sm" data-open-dialog="edit-name-dialog">✏️ Edit Name</button>
          <a href="${pageContext.request.contextPath}/sabhas" class="btn sm">📅 Sabha Schedule</a>
        </div>
      </section>

      <!-- Personal Bento KPI Strip -->
      <section class="bento-kpis" aria-label="Personal Overview Metrics">
        <div class="kpi-tile accent">
          <span class="kpi-label">Next Sabha</span>
          <span class="kpi-value kpi-value-sm"><c:out value="${nextSabhaCountdown}"/></span>
          <span class="kpi-sub">
            <c:choose>
              <c:when test="${nextSabha != null}">
                <c:out value="${nextSabha.formattedDate}"/>
              </c:when>
              <c:otherwise>No sabha scheduled yet</c:otherwise>
            </c:choose>
          </span>
        </div>
        <div class="kpi-tile">
          <span class="kpi-label">My Synced Reminders</span>
          <span class="kpi-value">${activeSyncedCount}</span>
          <span class="kpi-sub">of ${fn:length(activeSabhas)} active sabha(s)</span>
        </div>
        <div class="kpi-tile">
          <span class="kpi-label">Calendar Auto-Sync</span>
          <span class="kpi-value kpi-value-sm">${currentUser.calendarSyncEnabled ? 'Active' : 'Off'}</span>
          <span class="kpi-sub">${currentUser.calendarSyncEnabled ? '1h popup & 24h email' : 'Connect below'}</span>
        </div>
        <div class="kpi-tile light">
          <span class="kpi-label">Registered Bhulku</span>
          <span class="kpi-value">${totalChildren}</span>
          <span class="kpi-sub">${pastSabhaCount} past sabha(s)</span>
        </div>
      </section>

      <!-- Main 2-Column Personal Workspace -->
      <div class="profile-grid">
        <!-- LEFT COLUMN: Calendar Auto-Sync & Upcoming Sabha Reminders -->
        <div class="profile-col-main">
          <c:if test="${googleOAuthEnabled}">
            <section class="cal-sync-banner${currentUser.calendarSyncEnabled ? ' synced' : ''}" aria-label="Google Calendar Sync Controls">
              <div class="cal-sync-left">
                <div class="cal-sync-icon" aria-hidden="true">${currentUser.calendarSyncEnabled ? '✅' : '🔔'}</div>
                <div class="cal-sync-copy">
                  <div class="cal-sync-head">
                    <c:choose>
                      <c:when test="${currentUser.calendarSyncEnabled}">
                        <span class="chip ok">✓ Google Calendar Auto-Sync Active</span>
                      </c:when>
                      <c:otherwise>
                        <span class="cal-sync-title">Automatic Google Calendar Reminders</span>
                      </c:otherwise>
                    </c:choose>
                  </div>
                  <p class="meta">
                    <c:choose>
                      <c:when test="${currentUser.calendarSyncEnabled}">
                        New &amp; updated sabhas sync automatically to your Google Calendar with 1-hour popup &amp; 24-hour email alerts.
                      </c:when>
                      <c:otherwise>
                        Connect once to automatically add every current &amp; future sabha to your Google Calendar with reminders.
                      </c:otherwise>
                    </c:choose>
                  </p>
                </div>
              </div>
              <div class="cal-sync-actions">
                <c:choose>
                  <c:when test="${currentUser.calendarSyncEnabled}">
                    <form method="post" action="${pageContext.request.contextPath}/calendar/sync-all" class="inline-form">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                      <input type="hidden" name="returnTo" value="/profile">
                      <button type="submit" class="btn ghost sm">↻ Sync Now</button>
                    </form>
                    <form method="post" action="${pageContext.request.contextPath}/calendar/disconnect" class="inline-form"
                          data-confirm="Disconnect automatic Google Calendar sync? Existing calendar events will remain untouched.">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                      <input type="hidden" name="returnTo" value="/profile">
                      <button type="submit" class="btn danger sm">Disconnect</button>
                    </form>
                  </c:when>
                  <c:otherwise>
                    <form method="post" action="${pageContext.request.contextPath}/calendar/sync-all" class="inline-form">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                      <input type="hidden" name="returnTo" value="/profile">
                      <button type="submit" class="btn sm">🔔 Connect &amp; Sync</button>
                    </form>
                  </c:otherwise>
                </c:choose>
              </div>
            </section>
          </c:if>

          <!-- My Sabha Reminders List -->
          <section class="card profile-panel" aria-label="Upcoming Sabhas & Personal Reminders">
            <div class="panel-head">
              <div>
                <h2 class="panel-title">My Upcoming Sabha Reminders</h2>
                <p class="meta">Track and add reminders for scheduled sabhas in one place</p>
              </div>
              <a href="${pageContext.request.contextPath}/sabhas" class="btn ghost sm">All Sabhas →</a>
            </div>

            <c:choose>
              <c:when test="${empty activeSabhas}">
                <div class="empty-inline">
                  <div class="empty-icon" aria-hidden="true">📅</div>
                  <h3>No upcoming sabhas scheduled</h3>
                  <p class="meta">As soon as an administrator schedules the next sabha, it will appear right here<c:if test="${currentUser.calendarSyncEnabled}"> and sync automatically to your Google Calendar</c:if>.</p>
                  <div class="empty-actions">
                    <a href="${pageContext.request.contextPath}/sabhas?page=past" class="btn ghost sm">Browse Past Sabhas</a>
                    <a href="${pageContext.request.contextPath}/bhulku" class="btn ghost sm">View Bhulku Directory</a>
                  </div>
                </div>
              </c:when>
              <c:otherwise>
                <div class="reminder-list">
                  <c:forEach var="s" items="${activeSabhas}">
                    <c:set var="remLink" value="${reminderLinks[s.id]}"/>
                    <div class="reminder-item">
                      <div class="reminder-info">
                        <div class="reminder-meta">
                          <span class="date">📅 <c:out value="${s.formattedDate}"/><c:if test="${not empty s.formattedTime}"> • <c:out value="${s.formattedTime}"/></c:if></span>
                          <c:if test="${s.today}">
                            <span class="chip solid">Today</span>
                          </c:if>
                        </div>
                        <div class="reminder-topic"><c:out value="${s.topic}"/></div>
                        <div class="meta">Vakta: <strong style="color:var(--ink);"><c:out value="${empty s.host ? 'Not assigned' : s.host}"/></strong></div>
                      </div>
                      <div class="reminder-actions">
                        <c:choose>
                          <c:when test="${remLink != null}">
                            <a class="chip ok" style="text-decoration:none;" href="<c:out value='${empty remLink ? s.googleCalendarUrl : remLink}'/>" target="_blank" rel="noopener">✓ Synced ↗</a>
                          </c:when>
                          <c:otherwise>
                            <form method="post" action="${pageContext.request.contextPath}/calendar/remind" class="inline-form">
                              <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                              <input type="hidden" name="sabhaId" value="${s.id}">
                              <input type="hidden" name="returnTo" value="/profile">
                              <button type="submit" class="btn sm">🔔 Remind</button>
                            </form>
                          </c:otherwise>
                        </c:choose>
                        <a class="btn ghost sm" href="${pageContext.request.contextPath}/calendar/ics?sabhaId=${s.id}" title="Download .ics invite">⬇ .ics</a>
                      </div>
                    </div>
                  </c:forEach>
                </div>
              </c:otherwise>
            </c:choose>
          </section>
        </div>

        <!-- RIGHT COLUMN: Access & Permissions, Updates, Quick Shortcuts -->
        <div class="profile-col-side">
          <!-- Role & Admin Access Card -->
          <section class="card profile-panel" aria-label="Account Access & Permissions">
            <div class="panel-head">
              <div>
                <h2 class="panel-title">Account &amp; Role Access</h2>
                <p class="meta">Your permissions in SAMARPIT IRANIWADI</p>
              </div>
              <span class="badge-role ${currentUser.admin ? 'admin' : 'viewer'}">${currentUser.admin ? 'Admin' : 'Viewer'}</span>
            </div>

            <c:choose>
              <c:when test="${currentUser.admin}">
                <p class="meta" style="line-height:1.55;">
                  You have full Administrator access to schedule sabhas, mark attendance, manage Bhulku profiles, and approve admin requests.
                </p>
                <div style="margin-top:14px;">
                  <a href="${pageContext.request.contextPath}/admin" class="btn sm">
                    🛡️ Open Admin Panel
                    <c:if test="${pendingCount > 0}">
                      <span class="chip solid" style="padding:1px 7px; font-size:11px;">${pendingCount}</span>
                    </c:if>
                  </a>
                </div>
              </c:when>
              <c:when test="${currentUser.pending}">
                <div class="status-callout pending">
                  <strong>⏳ Admin Request Pending</strong>
                  <p class="meta" style="margin-top:4px;">Your request is awaiting administrator review.</p>
                  <c:if test="${not empty currentUser.requestNote}">
                    <p class="meta" style="margin-top:6px;">Your note: <em>“<c:out value="${currentUser.requestNote}"/>”</em></p>
                  </c:if>
                </div>
                <div style="margin-top:14px;">
                  <button type="button" class="btn warn sm" data-open-dialog="req-admin-dialog">Update Request Note</button>
                </div>
              </c:when>
              <c:otherwise>
                <p class="meta" style="line-height:1.55;">
                  You can freely view all sabha schedules, attendance reports, Bhulku profiles, and sync sabha reminders to your Google Calendar. Need to schedule sabhas or mark attendance?
                </p>
                <div style="margin-top:14px;">
                  <button type="button" class="btn sm" data-open-dialog="req-admin-dialog">🛡️ Request Admin Access</button>
                </div>
              </c:otherwise>
            </c:choose>
          </section>

          <!-- Latest Sabha Updates (Viewer-safe Sabha-only feed) -->
          <section class="card profile-panel" aria-label="Latest Sabha Updates">
            <div class="panel-head">
              <div>
                <h2 class="panel-title">Latest Sabha Updates</h2>
                <p class="meta">Schedule changes in the last 24 hours</p>
              </div>
              <a href="${pageContext.request.contextPath}/logs" class="btn ghost sm">View All</a>
            </div>

            <c:choose>
              <c:when test="${empty recentUpdates}">
                <p class="meta" style="padding:12px 0;">No sabha schedule updates in the last 24 hours.</p>
              </c:when>
              <c:otherwise>
                <div class="mini-updates-list">
                  <c:forEach var="u" items="${recentUpdates}">
                    <div class="mini-update-item">
                      <div class="mini-update-title"><c:out value="${u.action}"/></div>
                      <c:if test="${not empty u.details}">
                        <div class="meta" style="font-size:12.5px;"><c:out value="${u.details}"/></div>
                      </c:if>
                      <div class="meta" style="font-size:11.5px; margin-top:2px;"><c:out value="${u.timeAgo}"/></div>
                    </div>
                  </c:forEach>
                </div>
              </c:otherwise>
            </c:choose>
          </section>

          <!-- Quick Navigation Shortcuts -->
          <section class="card profile-panel" aria-label="Quick Shortcuts">
            <h2 class="panel-title" style="margin-bottom:12px;">Quick Navigation</h2>
            <div class="shortcut-grid">
              <a href="${pageContext.request.contextPath}/sabhas" class="shortcut-tile">
                <span class="shortcut-ico">📅</span>
                <span class="shortcut-lbl">Sabhas</span>
              </a>
              <a href="${pageContext.request.contextPath}/attendance" class="shortcut-tile">
                <span class="shortcut-ico">✅</span>
                <span class="shortcut-lbl">Attendance</span>
              </a>
              <a href="${pageContext.request.contextPath}/bhulku" class="shortcut-tile">
                <span class="shortcut-ico">🧒</span>
                <span class="shortcut-lbl">Bhulku</span>
              </a>
              <a href="${pageContext.request.contextPath}/logs" class="shortcut-tile">
                <span class="shortcut-ico">📋</span>
                <span class="shortcut-lbl">Updates</span>
              </a>
            </div>
          </section>
        </div>
      </div>
    </main>
  </div>

  <!-- Edit Display Name Modal -->
  <dialog id="edit-name-dialog" closedby="any" aria-labelledby="edit-name-title">
    <form method="post" action="${pageContext.request.contextPath}/profile">
      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
      <input type="hidden" name="action" value="update-name">
      <span class="chip" style="margin-bottom:10px;">👤 Profile Settings</span>
      <h1 id="edit-name-title" class="dialog-title">Update Display Name</h1>
      <p class="meta" style="margin:6px 0 16px;">Choose how your name appears in the header and your personal dashboard.</p>
      <label for="profile_name_input">Display Name *</label>
      <input id="profile_name_input" name="name" type="text" required minlength="2" maxlength="80"
             value="<c:out value='${currentUser.name}'/>" autocomplete="name" autofocus>
      <div class="row" style="margin-top:22px;">
        <button type="button" class="btn ghost" data-close-dialog>Cancel</button>
        <button type="submit" class="btn">Save Name</button>
      </div>
    </form>
  </dialog>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220"></script>
</body>
</html>
