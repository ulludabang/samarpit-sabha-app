<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="light dark">
  <meta name="theme-color" content="#ec7a0c">
  <title>Sabha Schedule — SAMARPIT IRANIWADI</title>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Baloo+2:wght@600;700&family=Hind:wght@400;500;600;700&display=swap">
  <link rel="icon" href="${pageContext.request.contextPath}/assets/img/icon-192.png">
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/styles.css">
</head>
<body>
  <%@ include file="/WEB-INF/views/fragments/header.jspf" %>

  <div class="wrap">
    <main>
      <%@ include file="/WEB-INF/views/fragments/role_banner.jspf" %>

      <div class="row" style="margin-top: 14px;">
        <h2 style="margin: 0;">Sabha Schedule</h2>
        <c:if test="${currentUser.admin}">
          <button type="button" class="btn" data-act="addS" data-today="<c:out value='${todayIso}'/>">+ Add Sabha</button>
        </c:if>
      </div>

      <div class="pages" role="navigation" aria-label="Sabha pages">
        <a href="${pageContext.request.contextPath}/sabhas?page=past" <c:if test="${sabhaPage == 'past'}">aria-current="true"</c:if>>
          Past (${fn:length(pastSabhas)})
        </a>
        <a href="${pageContext.request.contextPath}/sabhas?page=up" <c:if test="${sabhaPage == 'up'}">aria-current="true"</c:if>>
          Upcoming (${fn:length(upcomingSabhas)})
        </a>
        <a href="${pageContext.request.contextPath}/sabhas?page=cur" <c:if test="${sabhaPage == 'cur'}">aria-current="true"</c:if>>
          Current (${currentSabha != null ? 1 : 0})
        </a>
      </div>

      <c:choose>
        <%-- PAST SABHAS --%>
        <c:when test="${sabhaPage == 'past'}">
          <h2>Past Sabhas</h2>
          <c:choose>
            <c:when test="${empty pastSabhas}">
              <div class="card empty">
                <h3>No past sabha</h3>
                <p class="meta">Sabhas that have ended or are dated before today appear here.</p>
              </div>
            </c:when>
            <c:otherwise>
              <c:forEach var="s" items="${pastSabhas}">
                <article class="card">
                  <div class="row">
                    <span class="date"><c:out value="${s.formattedDate}"/></span>
                    <c:if test="${s.ended}"><span class="chip ended">Ended</span></c:if>
                  </div>
                  <div class="topic"><c:out value="${s.topic}"/></div>
                  <div class="meta">Vakta: <strong><c:out value="${empty s.host ? 'Not assigned' : s.host}"/></strong></div>
                  <c:choose>
                    <c:when test="${not empty s.recap}">
                      <p class="recap"><c:out value="${s.recap}"/></p>
                    </c:when>
                    <c:otherwise>
                      <p class="meta">No recap recorded.</p>
                    </c:otherwise>
                  </c:choose>
                  <div class="row" style="margin-top:10px; gap:6px; flex-wrap:wrap;">
                    <span class="meta">
                      <c:choose>
                        <c:when test="${s.markedCount > 0}">
                          <strong>${s.presentCount}</strong> of ${totalChildren} present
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
                          <button type="submit" class="btn ghost sm danger">Delete</button>
                        </form>
                      </c:if>
                    </span>
                  </div>
                </article>
              </c:forEach>
            </c:otherwise>
          </c:choose>
        </c:when>

        <%-- UPCOMING SABHAS --%>
        <c:when test="${sabhaPage == 'up'}">
          <h2>Upcoming Sabhas</h2>
          <c:choose>
            <c:when test="${empty upcomingSabhas}">
              <div class="card empty">
                <h3>Nothing upcoming</h3>
                <p class="meta">Add the next sabha with its date, topic and vakta.</p>
              </div>
            </c:when>
            <c:otherwise>
              <c:forEach var="s" items="${upcomingSabhas}">
                <article class="card">
                  <div class="row">
                    <span class="date"><c:out value="${s.formattedDate}"/></span>
                  </div>
                  <div class="topic"><c:out value="${s.topic}"/></div>
                  <div class="meta">Vakta: <strong><c:out value="${empty s.host ? 'Not assigned' : s.host}"/></strong></div>
                  <c:if test="${not empty s.recap}">
                    <p class="recap"><c:out value="${s.recap}"/></p>
                  </c:if>
                  <div class="row" style="margin-top:10px; gap:6px; flex-wrap:wrap;">
                    <span class="meta">
                      <c:choose>
                        <c:when test="${s.markedCount > 0}">
                          <strong>${s.presentCount}</strong> of ${totalChildren} present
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
                                data-topic="<c:out value='${s.topic}'/>"
                                data-host="<c:out value='${s.host}'/>"
                                data-recap="<c:out value='${s.recap}'/>">Edit</button>
                        <form method="post" action="${pageContext.request.contextPath}/sabhas" class="inline-form"
                              data-confirm="End this sabha and move it to Past Sabhas? It cannot be edited afterwards.">
                          <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                          <input type="hidden" name="action" value="end">
                          <input type="hidden" name="id" value="${s.id}">
                          <button type="submit" class="btn ghost sm" style="color:#d97706;border-color:#fde68a;">End Sabha</button>
                        </form>
                      </c:if>
                    </span>
                  </div>
                </article>
              </c:forEach>
            </c:otherwise>
          </c:choose>
        </c:when>

        <%-- CURRENT SABHA --%>
        <c:otherwise>
          <h2>Current Sabha</h2>
          <c:choose>
            <c:when test="${empty currentSabha}">
              <div class="card empty">
                <h3>No current sabha</h3>
                <p class="meta">Add a sabha dated today or later, or check past sabhas.</p>
              </div>
            </c:when>
            <c:otherwise>
              <article class="card cur">
                <div class="row">
                  <span class="date"><c:out value="${currentSabha.formattedDate}"/></span>
                  <span class="chip">${currentSabha.today ? 'Today' : 'Next'}</span>
                </div>
                <div class="topic"><c:out value="${currentSabha.topic}"/></div>
                <div class="meta">Vakta: <strong><c:out value="${empty currentSabha.host ? 'Not assigned' : currentSabha.host}"/></strong></div>
                <c:if test="${not empty currentSabha.recap}">
                  <p class="recap"><c:out value="${currentSabha.recap}"/></p>
                </c:if>
                <div class="row" style="margin-top:10px; gap:6px; flex-wrap:wrap;">
                  <span class="meta">
                    <c:choose>
                      <c:when test="${currentSabha.markedCount > 0}">
                        <strong>${currentSabha.presentCount}</strong> of ${totalChildren} present
                      </c:when>
                      <c:otherwise>Attendance not marked</c:otherwise>
                    </c:choose>
                  </span>
                  <span style="display:flex; gap:6px; flex-wrap:wrap;">
                    <a class="btn ghost sm" href="${pageContext.request.contextPath}/attendance?sabhaId=${currentSabha.id}">Attendance</a>
                    <c:if test="${currentUser.admin}">
                      <button type="button" class="btn ghost sm" data-act="editS"
                              data-id="${currentSabha.id}"
                              data-date="<c:out value='${currentSabha.dateIso}'/>"
                              data-topic="<c:out value='${currentSabha.topic}'/>"
                              data-host="<c:out value='${currentSabha.host}'/>"
                              data-recap="<c:out value='${currentSabha.recap}'/>">Edit</button>
                      <form method="post" action="${pageContext.request.contextPath}/sabhas" class="inline-form"
                            data-confirm="End this sabha and move it to Past Sabhas? It cannot be edited afterwards.">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="action" value="end">
                        <input type="hidden" name="id" value="${currentSabha.id}">
                        <button type="submit" class="btn ghost sm" style="color:#d97706;border-color:#fde68a;">End Sabha</button>
                      </form>
                    </c:if>
                  </span>
                </div>
              </article>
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

        <label for="sabha-date">Date *</label>
        <input id="sabha-date" name="date" type="date" required autofocus>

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
            <button type="submit" form="sabha-delete-form" class="btn ghost danger" data-confirm-tap>Delete</button>
          </span>
          <span style="display:flex; gap:8px; margin-left:auto;">
            <button type="button" class="btn ghost" data-close-dialog>Cancel</button>
            <button type="submit" class="btn">Save</button>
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
  <script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
