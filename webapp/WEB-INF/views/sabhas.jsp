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
  <title>Sabha Schedule — SAMARPIT IRANIWADI</title>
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
      <%@ include file="/WEB-INF/views/fragments/role_banner.jspf" %>

      <div class="page-head">
        <div>
          <h1 class="page-title">Sabha Schedule</h1>
          <p class="page-sub">Plan weekly sabhas, assign vaktas, and track live attendance</p>
        </div>
        <c:if test="${currentUser.admin}">
          <button type="button" class="btn" data-act="addS" data-today="<c:out value='${todayIso}'/>">+ Add Sabha</button>
        </c:if>
      </div>

      <!-- Bento KPI Strip -->
      <section class="bento-kpis" aria-label="Overview metrics">
        <div class="kpi-tile accent">
          <span class="kpi-label">Current Sabha</span>
          <span class="kpi-value">${currentSabha != null ? 1 : 0}</span>
        </div>
        <div class="kpi-tile">
          <span class="kpi-label">Upcoming</span>
          <span class="kpi-value">${fn:length(upcomingSabhas)}</span>
        </div>
        <div class="kpi-tile">
          <span class="kpi-label">Past Sabhas</span>
          <span class="kpi-value">${fn:length(pastSabhas)}</span>
        </div>
        <div class="kpi-tile light">
          <span class="kpi-label">Registered Bhulku</span>
          <span class="kpi-value">${totalChildren}</span>
        </div>
      </section>

      <!-- Google Calendar Auto-Sync Banner -->
      <c:if test="${googleOAuthEnabled}">
        <section class="cal-sync-banner${currentUser.calendarSyncEnabled ? ' synced' : ''}" aria-label="Google Calendar Auto-Sync">
          <div class="cal-sync-left">
            <div class="cal-sync-icon" aria-hidden="true">${currentUser.calendarSyncEnabled ? '✅' : '🔔'}</div>
            <div class="cal-sync-copy">
              <c:choose>
                <c:when test="${currentUser.calendarSyncEnabled}">
                  <div class="cal-sync-head">
                    <span class="chip ok">✓ Google Calendar Auto-Sync Active</span>
                  </div>
                  <p class="meta">All current &amp; newly scheduled sabhas automatically sync to your Google Calendar with 1-hour popup &amp; 24-hour email reminders.</p>
                </c:when>
                <c:otherwise>
                  <div class="cal-sync-head">
                    <span class="cal-sync-title">Automatic Google Calendar Reminders</span>
                  </div>
                  <p class="meta">Connect Google Calendar once to automatically sync every current &amp; future sabha with 1-hour popup &amp; 24-hour email reminders.</p>
                </c:otherwise>
              </c:choose>
            </div>
          </div>
          <div class="cal-sync-actions">
            <c:choose>
              <c:when test="${currentUser.calendarSyncEnabled}">
                <form method="post" action="${pageContext.request.contextPath}/calendar/sync-all" class="inline-form">
                  <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                  <input type="hidden" name="page" value="<c:out value='${sabhaPage}'/>">
                  <button type="submit" class="btn ghost sm">↻ Sync Upcoming Now</button>
                </form>
                <form method="post" action="${pageContext.request.contextPath}/calendar/disconnect" class="inline-form"
                      data-confirm="Disconnect automatic Google Calendar sync? Events already added to your calendar will remain.">
                  <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                  <input type="hidden" name="page" value="<c:out value='${sabhaPage}'/>">
                  <button type="submit" class="btn danger sm">Disconnect</button>
                </form>
              </c:when>
              <c:otherwise>
                <form method="post" action="${pageContext.request.contextPath}/calendar/sync-all" class="inline-form">
                  <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                  <input type="hidden" name="page" value="<c:out value='${sabhaPage}'/>">
                  <button type="submit" class="btn sm">🔔 Connect &amp; Sync Google Calendar</button>
                </form>
              </c:otherwise>
            </c:choose>
          </div>
        </section>
      </c:if>

      <div class="pages" role="navigation" aria-label="Sabha pages">
        <a href="${pageContext.request.contextPath}/sabhas?page=cur" <c:if test="${sabhaPage == 'cur'}">aria-current="true"</c:if>>
          Current (${currentSabha != null ? 1 : 0})
        </a>
        <a href="${pageContext.request.contextPath}/sabhas?page=up" <c:if test="${sabhaPage == 'up'}">aria-current="true"</c:if>>
          Upcoming (${fn:length(upcomingSabhas)})
        </a>
        <a href="${pageContext.request.contextPath}/sabhas?page=past" <c:if test="${sabhaPage == 'past'}">aria-current="true"</c:if>>
          Past (${fn:length(pastSabhas)})
        </a>
      </div>

      <c:choose>
        <%-- PAST SABHAS --%>
        <c:when test="${sabhaPage == 'past'}">
          <c:choose>
            <c:when test="${empty pastSabhas}">
              <div class="card empty">
                <div class="empty-icon" aria-hidden="true">🗂️</div>
                <h3>No past sabhas yet</h3>
                <p class="meta">Sabhas that have ended or are dated before today appear here.</p>
                <div class="empty-actions">
                  <a href="${pageContext.request.contextPath}/sabhas?page=cur" class="btn ghost sm">View Current</a>
                  <a href="${pageContext.request.contextPath}/profile" class="btn ghost sm">Open My Dashboard</a>
                </div>
              </div>
            </c:when>
            <c:otherwise>
              <div class="bento-grid-2">
                <c:forEach var="s" items="${pastSabhas}">
                  <c:set var="pct" value="${totalChildren > 0 ? (s.presentCount * 100) / totalChildren : 0}"/>
                  <article class="card">
                    <div class="row">
                      <span class="date">📅 <c:out value="${s.formattedDate}"/></span>
                      <span class="chip ended">${s.ended ? 'Ended' : 'Past'}</span>
                    </div>
                    <div class="topic"><c:out value="${s.topic}"/></div>
                    <div class="meta">Vakta: <strong style="color:var(--ink);"><c:out value="${empty s.host ? 'Not assigned' : s.host}"/></strong></div>
                    <c:choose>
                      <c:when test="${not empty s.recap}">
                        <p class="recap"><c:out value="${s.recap}"/></p>
                      </c:when>
                      <c:otherwise>
                        <p class="meta" style="margin:10px 0;">No recap recorded.</p>
                      </c:otherwise>
                    </c:choose>

                    <div style="margin-top:auto; padding-top:10px;">
                      <div class="progress-track">
                        <div class="progress-fill" style="width:${s.markedCount > 0 ? pct : 0}%;"></div>
                      </div>
                      <div class="row" style="margin-top:10px; gap:8px; flex-wrap:wrap;">
                        <span class="meta">
                          <c:choose>
                            <c:when test="${s.markedCount > 0}">
                              <strong style="color:var(--ink);">${s.presentCount}</strong> / ${totalChildren} present
                            </c:when>
                            <c:otherwise>Attendance not marked</c:otherwise>
                          </c:choose>
                        </span>
                        <span style="display:flex; gap:6px;">
                          <a class="btn ghost sm" href="${pageContext.request.contextPath}/attendance?sabhaId=${s.id}">Attendance</a>
                          <c:if test="${currentUser.admin}">
                            <form method="post" action="${pageContext.request.contextPath}/sabhas" class="inline-form"
                                  data-confirm="Are you sure you want to permanently delete this past sabha? Attendance records for this sabha will also be removed.">
                              <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                              <input type="hidden" name="action" value="delete">
                              <input type="hidden" name="page" value="past">
                              <input type="hidden" name="id" value="${s.id}">
                              <button type="submit" class="btn danger sm">Delete</button>
                            </form>
                          </c:if>
                        </span>
                      </div>
                    </div>
                  </article>
                </c:forEach>
              </div>
            </c:otherwise>
          </c:choose>
        </c:when>

        <%-- UPCOMING SABHAS --%>
        <c:when test="${sabhaPage == 'up'}">
          <c:choose>
            <c:when test="${empty upcomingSabhas}">
              <div class="card empty">
                <div class="empty-icon" aria-hidden="true">🗓️</div>
                <h3>Nothing upcoming yet</h3>
                <p class="meta">Future sabhas with their date, topic, and vakta will appear here.</p>
                <div class="empty-actions">
                  <c:if test="${currentUser.admin}">
                    <button type="button" class="btn sm" data-act="addS" data-today="<c:out value='${todayIso}'/>">+ Schedule Sabha</button>
                  </c:if>
                  <a href="${pageContext.request.contextPath}/profile" class="btn ghost sm">Open My Dashboard</a>
                </div>
              </div>
            </c:when>
            <c:otherwise>
              <div class="bento-grid-2">
                <c:forEach var="s" items="${upcomingSabhas}">
                  <c:set var="remLink" value="${reminderLinks[s.id]}"/>
                  <article class="card">
                    <div class="row">
                      <span class="date">📅 <c:out value="${s.formattedDate}"/><c:if test="${not empty s.formattedTime}"> • <c:out value="${s.formattedTime}"/></c:if></span>
                      <span class="chip">Upcoming</span>
                    </div>
                    <div class="topic"><c:out value="${s.topic}"/></div>
                    <div class="meta">Vakta: <strong style="color:var(--ink);"><c:out value="${empty s.host ? 'Not assigned' : s.host}"/></strong></div>
                    <c:if test="${not empty s.recap}">
                      <p class="recap"><c:out value="${s.recap}"/></p>
                    </c:if>

                    <div style="display:flex; gap:6px; flex-wrap:wrap; margin-top:12px;">
                      <c:choose>
                        <c:when test="${remLink != null}">
                          <a class="chip ok" style="text-decoration:none;" href="<c:out value='${empty remLink ? s.googleCalendarUrl : remLink}'/>" target="_blank" rel="noopener">✓ Reminder Set</a>
                        </c:when>
                        <c:otherwise>
                          <form method="post" action="${pageContext.request.contextPath}/calendar/remind" class="inline-form">
                            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                            <input type="hidden" name="sabhaId" value="${s.id}">
                            <input type="hidden" name="page" value="up">
                            <button type="submit" class="btn sm" title="Auto-add event with 1h popup &amp; 24h email reminders in Google Calendar">🔔 Google Reminder</button>
                          </form>
                        </c:otherwise>
                      </c:choose>
                      <a class="btn ghost sm" href="<c:out value='${s.googleCalendarUrl}'/>" target="_blank" rel="noopener" title="Open pre-filled event in Google Calendar">📅 Google Cal</a>
                      <a class="btn ghost sm" href="${pageContext.request.contextPath}/calendar/ics?sabhaId=${s.id}" title="Download .ics invite with 1-day &amp; 1-hour reminders">⬇ .ics</a>
                    </div>

                    <div class="row" style="margin-top:auto; padding-top:14px; gap:6px; flex-wrap:wrap;">
                      <span class="meta">
                        <c:choose>
                          <c:when test="${s.markedCount > 0}">
                            <strong style="color:var(--ink);">${s.presentCount}</strong> / ${totalChildren} present
                          </c:when>
                          <c:otherwise>Attendance not marked</c:otherwise>
                        </c:choose>
                      </span>
                      <span style="display:flex; gap:6px; flex-wrap:wrap;">
                        <a class="btn ghost sm" href="${pageContext.request.contextPath}/attendance?sabhaId=${s.id}">Attendance</a>
                        <c:if test="${currentUser.admin}">
                          <button type="button" class="btn ghost sm" data-act="editS"
                                  data-id="${s.id}"
                                  data-date="<c:out value='${s.dateIso}'/>"
                                  data-time="<c:out value='${s.timeIso}'/>"
                                  data-topic="<c:out value='${s.topic}'/>"
                                  data-host="<c:out value='${s.host}'/>"
                                  data-recap="<c:out value='${s.recap}'/>">Edit</button>
                          <form method="post" action="${pageContext.request.contextPath}/sabhas" class="inline-form"
                                data-confirm="End this sabha and move it to Past Sabhas? It cannot be edited afterwards.">
                            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                            <input type="hidden" name="action" value="end">
                            <input type="hidden" name="id" value="${s.id}">
                            <button type="submit" class="btn warn sm">End Sabha</button>
                          </form>
                        </c:if>
                      </span>
                    </div>
                  </article>
                </c:forEach>
              </div>
            </c:otherwise>
          </c:choose>
        </c:when>

        <%-- CURRENT SABHA (Featured Orange Bento Showcase Frame) --%>
        <c:otherwise>
          <c:choose>
            <c:when test="${empty currentSabha}">
              <div class="card empty">
                <div class="empty-icon" aria-hidden="true">📅</div>
                <h3>No current sabha scheduled</h3>
                <p class="meta">When a sabha is scheduled for today or later, it will appear right here with live attendance &amp; calendar reminders.</p>
                <div class="empty-actions">
                  <c:if test="${currentUser.admin}">
                    <button type="button" class="btn sm" data-act="addS" data-today="<c:out value='${todayIso}'/>">+ Schedule Sabha</button>
                  </c:if>
                  <a href="${pageContext.request.contextPath}/sabhas?page=past" class="btn ghost sm">Browse Past Sabhas</a>
                  <a href="${pageContext.request.contextPath}/profile" class="btn ghost sm">👤 Open My Dashboard</a>
                </div>
              </div>
            </c:when>
            <c:otherwise>
              <c:set var="curPct" value="${totalChildren > 0 ? (currentSabha.presentCount * 100) / totalChildren : 0}"/>
              <c:set var="curRemLink" value="${reminderLinks[currentSabha.id]}"/>
              <section class="orange-frame" aria-label="Featured Current Sabha">
                <div class="orange-frame-header">
                  <span>✨ Featured Current Sabha</span>
                  <span class="chip solid">${currentSabha.today ? 'Happening Today' : 'Up Next'}</span>
                </div>
                <div class="orange-frame-inner">
                  <div class="row" style="flex-wrap:wrap;">
                    <span class="date">📅 <c:out value="${currentSabha.formattedDate}"/><c:if test="${not empty currentSabha.formattedTime}"> • <c:out value="${currentSabha.formattedTime}"/></c:if></span>
                    <span class="chip">Vakta: <c:out value="${empty currentSabha.host ? 'Not assigned' : currentSabha.host}"/></span>
                  </div>
                  <h2 class="topic" style="font-size:28px; margin-top:12px;"><c:out value="${currentSabha.topic}"/></h2>
                  <c:if test="${not empty currentSabha.recap}">
                    <p class="recap"><c:out value="${currentSabha.recap}"/></p>
                  </c:if>

                  <div style="margin-top:16px;">
                    <div class="row">
                      <span class="meta">
                        <c:choose>
                          <c:when test="${currentSabha.markedCount > 0}">
                            Attendance: <strong style="color:var(--ink);">${currentSabha.presentCount}</strong> of ${totalChildren} bhulku present
                          </c:when>
                          <c:otherwise>Attendance not marked yet</c:otherwise>
                        </c:choose>
                      </span>
                      <c:if test="${currentSabha.markedCount > 0 and totalChildren > 0}">
                        <span class="meta" style="font-weight:700; color:#ff9c47;">${curPct}%</span>
                      </c:if>
                    </div>
                    <div class="progress-track">
                      <div class="progress-fill" style="width:${currentSabha.markedCount > 0 ? curPct : 0}%;"></div>
                    </div>
                  </div>

                  <div class="row" style="margin-top:18px; gap:8px; flex-wrap:wrap; justify-content:flex-start;">
                    <c:choose>
                      <c:when test="${curRemLink != null}">
                        <a class="btn-approve" style="text-decoration:none; padding:10px 18px; font-size:14px;"
                           href="<c:out value='${empty curRemLink ? currentSabha.googleCalendarUrl : curRemLink}'/>" target="_blank" rel="noopener">✓ Google Reminder Set</a>
                      </c:when>
                      <c:otherwise>
                        <form method="post" action="${pageContext.request.contextPath}/calendar/remind" class="inline-form">
                          <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                          <input type="hidden" name="sabhaId" value="${currentSabha.id}">
                          <input type="hidden" name="page" value="cur">
                          <button type="submit" class="btn" title="Auto-add event with 1h popup &amp; 24h email reminders in Google Calendar">🔔 Remind in Google Calendar</button>
                        </form>
                      </c:otherwise>
                    </c:choose>

                    <a class="btn ghost" href="<c:out value='${currentSabha.googleCalendarUrl}'/>" target="_blank" rel="noopener">📅 Quick Add</a>
                    <a class="btn ghost" href="${pageContext.request.contextPath}/calendar/ics?sabhaId=${currentSabha.id}">⬇ .ics</a>
                    <a class="btn ghost" href="${pageContext.request.contextPath}/attendance?sabhaId=${currentSabha.id}">✅ Attendance</a>

                    <c:if test="${currentUser.admin}">
                      <button type="button" class="btn ghost" data-act="editS"
                              data-id="${currentSabha.id}"
                              data-date="<c:out value='${currentSabha.dateIso}'/>"
                              data-time="<c:out value='${currentSabha.timeIso}'/>"
                              data-topic="<c:out value='${currentSabha.topic}'/>"
                              data-host="<c:out value='${currentSabha.host}'/>"
                              data-recap="<c:out value='${currentSabha.recap}'/>">Edit</button>
                      <form method="post" action="${pageContext.request.contextPath}/sabhas" class="inline-form"
                            data-confirm="End this sabha and move it to Past Sabhas? It cannot be edited afterwards.">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="action" value="end">
                        <input type="hidden" name="id" value="${currentSabha.id}">
                        <button type="submit" class="btn warn">End Sabha</button>
                      </form>
                    </c:if>
                  </div>
                </div>
              </section>
            </c:otherwise>
          </c:choose>
        </c:otherwise>
      </c:choose>
    </main>
  </div>

  <c:if test="${currentUser.admin}">
    <dialog id="sabha-dialog" closedby="any" aria-labelledby="sabha-dialog-title">
      <h1 id="sabha-dialog-title" class="dialog-title">Add New Sabha</h1>
      <form id="sabha-form" method="post" action="${pageContext.request.contextPath}/sabhas">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <input type="hidden" name="action" value="save">
        <input type="hidden" name="page" value="<c:out value='${sabhaPage}'/>">
        <input type="hidden" id="sabha-id" name="id" value="">

        <div class="bento-grid-2" style="gap:10px;">
          <div>
            <label for="sabha-date">Date *</label>
            <input id="sabha-date" name="date" type="date" required autofocus>
          </div>
          <div>
            <label for="sabha-time">Start Time (IST)</label>
            <input id="sabha-time" name="time" type="time">
          </div>
        </div>

        <label for="sabha-topic">Topic *</label>
        <input id="sabha-topic" name="topic" type="text" required autocomplete="off" placeholder="Sabha topic">

        <label for="sabha-host">Vakta (Speaker)</label>
        <input id="sabha-host" name="host" list="hosts" autocomplete="off" placeholder="Select or type speaker">
        <datalist id="hosts">
          <c:forEach var="bName" items="${bhulkuNames}">
            <option value="<c:out value='${bName}'/>"></option>
          </c:forEach>
        </datalist>

        <label for="sabha-recap">Recap</label>
        <textarea id="sabha-recap" name="recap" rows="4" placeholder="What was covered in this sabha?"></textarea>

        <div class="row" style="margin-top: 22px;">
          <span id="sabha-delete-wrap" style="display:none;">
            <button type="submit" form="sabha-delete-form" class="btn danger sm" data-confirm-tap>Delete</button>
          </span>
          <span style="display:flex; gap:8px; margin-left:auto;">
            <button type="button" class="btn ghost" data-close-dialog>Cancel</button>
            <button type="submit" class="btn">Save Sabha</button>
          </span>
        </div>
      </form>
      <form id="sabha-delete-form" method="post" action="${pageContext.request.contextPath}/sabhas" style="display:none;">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <input type="hidden" name="action" value="delete">
        <input type="hidden" name="page" value="<c:out value='${sabhaPage}'/>">
        <input type="hidden" id="sabha-delete-id" name="id" value="">
      </form>
    </dialog>
  </c:if>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220"></script>
</body>
</html>
