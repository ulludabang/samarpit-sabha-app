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
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/styles.css?v=20261220b">
</head>
<body>
  <%@ include file="/WEB-INF/views/fragments/header.jspf" %>

  <div class="wrap">
    <main>
      <!-- Minimal Personal Profile Hero -->
      <section class="profile-hero" aria-label="User Profile">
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
                <span class="chip ok">✓ Calendar Auto-Sync On</span>
              </c:if>
            </div>
            <p class="profile-email"><c:out value="${currentUser.email}"/> · Joined <c:out value="${currentUser.joinedFormatted}"/></p>
          </div>
        </div>

        <div class="profile-hero-actions">
          <button type="button" class="btn ghost sm" data-open-dialog="edit-name-dialog">Edit Name</button>
        </div>
      </section>

      <!-- Compact 3-Tile Personal Summary -->
      <section class="profile-kpis" aria-label="Personal Summary">
        <div class="kpi-tile accent">
          <span class="kpi-label">Next Sabha</span>
          <span class="kpi-value kpi-value-sm"><c:out value="${nextSabhaCountdown}"/></span>
          <span class="kpi-sub">
            <c:choose>
              <c:when test="${nextSabha != null}"><c:out value="${nextSabha.formattedDate}"/></c:when>
              <c:otherwise>Nothing scheduled</c:otherwise>
            </c:choose>
          </span>
        </div>
        <div class="kpi-tile">
          <span class="kpi-label">Upcoming Sabhas</span>
          <span class="kpi-value">${fn:length(activeSabhas)}</span>
          <span class="kpi-sub">${activeSyncedCount} in your calendar</span>
        </div>
        <div class="kpi-tile light">
          <span class="kpi-label">Registered Bhulku</span>
          <span class="kpi-value">${totalChildren}</span>
          <span class="kpi-sub">${pastSabhaCount} past sabha(s)</span>
        </div>
      </section>

      <!-- Clean 2-Column Personal Workspace -->
      <div class="profile-grid">
        <!-- LEFT: My Upcoming Sabha Reminders -->
        <div class="profile-col-main">
          <section class="card profile-panel" aria-label="My Upcoming Sabha Reminders">
            <div class="panel-head">
              <div>
                <h2 class="panel-title">My Upcoming Sabha Reminders</h2>
                <p class="meta">
                  <c:choose>
                    <c:when test="${currentUser.calendarSyncEnabled}">
                      All scheduled sabhas sync automatically to your Google Calendar with 1h &amp; 24h reminders.
                    </c:when>
                    <c:otherwise>
                      Upcoming sabhas scheduled for SAMARPIT IRANIWADI.
                    </c:otherwise>
                  </c:choose>
                </p>
              </div>
            </div>

            <c:choose>
              <c:when test="${empty activeSabhas}">
                <div class="empty-inline">
                  <div class="empty-icon" aria-hidden="true">📅</div>
                  <h3>No upcoming sabhas yet</h3>
                  <p class="meta">New sabhas will appear here<c:if test="${currentUser.calendarSyncEnabled}"> and be added to your Google Calendar automatically</c:if>.</p>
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
                            <a class="chip ok" style="text-decoration:none;" href="<c:out value='${empty remLink ? s.googleCalendarUrl : remLink}'/>" target="_blank" rel="noopener">✓ In Calendar ↗</a>
                          </c:when>
                          <c:when test="${currentUser.calendarSyncEnabled}">
                            <span class="chip ok">✓ Auto-Synced</span>
                          </c:when>
                          <c:otherwise>
                            <a class="btn ghost sm" href="<c:out value='${s.googleCalendarUrl}'/>" target="_blank" rel="noopener">📅 Add</a>
                          </c:otherwise>
                        </c:choose>
                      </div>
                    </div>
                  </c:forEach>
                </div>
              </c:otherwise>
            </c:choose>
          </section>
        </div>

        <!-- RIGHT: Calendar Sync + Access + Sabha Updates -->
        <div class="profile-col-side">
          <c:if test="${googleOAuthEnabled}">
            <section class="card profile-panel" aria-label="Google Calendar Auto-Sync">
              <div class="panel-head">
                <div>
                  <h2 class="panel-title">Google Calendar</h2>
                  <p class="meta">Automatic sabha events &amp; reminders</p>
                </div>
                <c:if test="${currentUser.calendarSyncEnabled}">
                  <span class="chip ok">Active</span>
                </c:if>
              </div>

              <c:choose>
                <c:when test="${currentUser.calendarSyncEnabled}">
                  <p class="meta" style="line-height:1.55;">
                    Connected. Every new or updated sabha is automatically created in your Google Calendar with 1-hour popup and 24-hour email reminders.
                  </p>
                  <div style="margin-top:12px;">
                    <form method="post" action="${pageContext.request.contextPath}/calendar/disconnect" class="inline-form"
                          data-confirm="Turn off automatic Google Calendar sync?">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                      <input type="hidden" name="returnTo" value="/profile">
                      <button type="submit" class="btn ghost sm">Disconnect</button>
                    </form>
                  </div>
                </c:when>
                <c:otherwise>
                  <p class="meta" style="line-height:1.55;">
                    Connect once to automatically add every current &amp; future sabha to your Google Calendar with reminders.
                  </p>
                  <div style="margin-top:14px;">
                    <form method="post" action="${pageContext.request.contextPath}/calendar/sync-all" class="inline-form">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                      <input type="hidden" name="returnTo" value="/profile">
                      <button type="submit" class="btn sm">Connect Google Calendar</button>
                    </form>
                  </div>
                </c:otherwise>
              </c:choose>
            </section>
          </c:if>

          <!-- Account & Role Access -->
          <section class="card profile-panel" aria-label="Account &amp; Role Access">
            <div class="panel-head">
              <div>
                <h2 class="panel-title">Account &amp; Role Access</h2>
              </div>
              <span class="badge-role ${currentUser.admin ? 'admin' : 'viewer'}">${currentUser.admin ? 'Admin' : 'Viewer'}</span>
            </div>

            <c:choose>
              <c:when test="${currentUser.admin}">
                <p class="meta" style="line-height:1.55;">Full administrator access enabled.</p>
                <div style="margin-top:12px;">
                  <a href="${pageContext.request.contextPath}/admin" class="btn sm">
                    🛡️ Admin Panel
                    <c:if test="${pendingCount > 0}">
                      <span class="chip solid" style="padding:1px 7px; font-size:11px;">${pendingCount}</span>
                    </c:if>
                  </a>
                </div>
              </c:when>
              <c:when test="${currentUser.pending}">
                <div class="status-callout pending">
                  <strong>⏳ Admin Request Pending</strong>
                  <c:if test="${not empty currentUser.requestNote}">
                    <p class="meta" style="margin-top:6px;">Note: <em>“<c:out value="${currentUser.requestNote}"/>”</em></p>
                  </c:if>
                </div>
                <div style="margin-top:12px;">
                  <button type="button" class="btn warn sm" data-open-dialog="req-admin-dialog">Update Request</button>
                </div>
              </c:when>
              <c:otherwise>
                <p class="meta" style="line-height:1.55;">View-only access. Request admin permissions if you help manage sabhas or attendance.</p>
                <div style="margin-top:12px;">
                  <button type="button" class="btn sm" data-open-dialog="req-admin-dialog">Request Admin</button>
                </div>
              </c:otherwise>
            </c:choose>
          </section>

          <!-- Latest Sabha Updates -->
          <section class="card profile-panel" aria-label="Latest Sabha Updates">
            <div class="panel-head">
              <div>
                <h2 class="panel-title">Latest Sabha Updates</h2>
              </div>
              <a href="${pageContext.request.contextPath}/logs" class="btn ghost sm">All Updates</a>
            </div>

            <c:choose>
              <c:when test="${empty recentUpdates}">
                <p class="meta">No sabha updates in the last 24 hours.</p>
              </c:when>
              <c:otherwise>
                <div class="mini-updates-list">
                  <c:forEach var="u" items="${recentUpdates}">
                    <div class="mini-update-item">
                      <div class="mini-update-title"><c:out value="${u.action}"/></div>
                      <div class="meta" style="font-size:11.5px; margin-top:2px;"><c:out value="${u.timeAgo}"/></div>
                    </div>
                  </c:forEach>
                </div>
              </c:otherwise>
            </c:choose>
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
      <h1 id="edit-name-title" class="dialog-title">Edit Display Name</h1>
      <label for="profile_name_input">Display Name *</label>
      <input id="profile_name_input" name="name" type="text" required minlength="2" maxlength="80"
             value="<c:out value='${currentUser.name}'/>" autocomplete="name" autofocus>
      <div class="row" style="margin-top:22px;">
        <button type="button" class="btn ghost" data-close-dialog>Cancel</button>
        <button type="submit" class="btn">Save</button>
      </div>
    </form>
  </dialog>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
