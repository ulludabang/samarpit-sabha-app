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
  <title>Attendance — SAMARPIT IRANIWADI</title>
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
      <%@ include file="/WEB-INF/views/fragments/role_banner.jspf" %>

      <div class="page-head">
        <div>
          <h1 class="page-title">Attendance Register</h1>
          <p class="page-sub">One-tap Present / Absent marking with automatic past-sabha lock</p>
        </div>
      </div>

      <c:choose>
        <c:when test="${empty sabhas or empty children}">
          <div class="card empty">
            <h3>Nothing to mark yet</h3>
            <p class="meta">Add at least one bhulku and one sabha to start taking attendance.</p>
          </div>
        </c:when>
        <c:otherwise>
          <c:set var="isLocked" value="${selectedSabha.past}"/>
          <c:set var="canModify" value="${currentUser.admin and not isLocked}"/>
          <c:set var="totalCount" value="${fn:length(children)}"/>
          <c:set var="attPct" value="${totalCount > 0 ? (presentCount * 100) / totalCount : 0}"/>

          <!-- Orange-framed Attendance Control Center -->
          <section class="orange-frame" aria-label="Attendance controls">
            <div class="orange-frame-header">
              <span>✅ Active Session</span>
              <c:choose>
                <c:when test="${isLocked}">
                  <span class="chip solid">🔒 Locked</span>
                </c:when>
                <c:otherwise>
                  <span class="chip solid">${attPct}% Present</span>
                </c:otherwise>
              </c:choose>
            </div>
            <div class="orange-frame-inner">
              <form method="get" action="${pageContext.request.contextPath}/attendance">
                <label for="sel" style="margin-top:0;">Select Sabha</label>
                <select id="sel" name="sabhaId">
                  <c:forEach var="s" items="${sabhas}">
                    <option value="${s.id}" <c:if test="${selectedSabha.id == s.id}">selected</c:if>>
                      <c:out value="${s.formattedDate}"/>: <c:out value="${s.topic}"/><c:if test="${s.ended}"> (Ended)</c:if><c:if test="${not s.ended and s.past}"> (Past)</c:if>
                    </option>
                  </c:forEach>
                </select>
              </form>

              <c:if test="${isLocked}">
                <div class="alert-lock">
                  <span style="font-size:18px;">🔒</span>
                  <span><strong>Attendance Locked:</strong> This sabha has ended or is in the past. Records are finalized and view-only.</span>
                </div>
              </c:if>

              <div class="progress-track" style="margin-top:16px;">
                <div class="progress-fill" style="width:${attPct}%;"></div>
              </div>

              <div class="row" style="margin-top:14px; flex-wrap:wrap; gap:10px;">
                <div style="display:flex; gap:8px; flex-wrap:wrap;">
                  <span class="chip ok"><strong>${presentCount}</strong> Present</span>
                  <span class="chip ended"><strong>${absentCount}</strong> Absent</span>
                  <span class="chip"><strong>${unmarkedCount}</strong> Unmarked</span>
                </div>
                <c:if test="${canModify}">
                  <form method="post" action="${pageContext.request.contextPath}/attendance" class="inline-form">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="action" value="allPresent">
                    <input type="hidden" name="sabhaId" value="${selectedSabha.id}">
                    <button type="submit" class="btn sm">Mark All Present</button>
                  </form>
                </c:if>
              </div>
            </div>
          </section>

          <!-- Responsive 2-column Bhulku Attendance Grid -->
          <div class="bento-grid-2">
            <c:forEach var="k" items="${children}">
              <c:set var="st" value="${attMap[k.id]}"/>
              <div class="card row" style="padding: 14px 16px;">
                <div style="display:flex; align-items:center; gap:12px; min-width:0;">
                  <span class="user-avatar-initial" style="width:36px; height:36px; border-radius:12px;">
                    <c:out value="${fn:toUpperCase(fn:substring(k.name, 0, 1))}"/>
                  </span>
                  <div style="min-width:0;">
                    <strong style="display:block; font-size:15px;"><c:out value="${k.name}"/></strong>
                    <c:if test="${not empty k.cls}">
                      <span class="meta" style="font-size:12.5px;"><c:out value="${k.cls}"/></span>
                    </c:if>
                  </div>
                </div>

                <div class="seg" role="group" aria-label="Attendance for <c:out value='${k.name}'/>">
                  <form method="post" action="${pageContext.request.contextPath}/attendance" class="inline-form">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="action" value="mark">
                    <input type="hidden" name="sabhaId" value="${selectedSabha.id}">
                    <input type="hidden" name="childId" value="${k.id}">
                    <input type="hidden" name="status" value="1">
                    <button type="submit" class="${st == 1 ? 'on-p' : ''}"
                            aria-pressed="${st == 1}" <c:if test="${not canModify}">disabled</c:if>>Present</button>
                  </form>
                  <form method="post" action="${pageContext.request.contextPath}/attendance" class="inline-form">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="action" value="mark">
                    <input type="hidden" name="sabhaId" value="${selectedSabha.id}">
                    <input type="hidden" name="childId" value="${k.id}">
                    <input type="hidden" name="status" value="0">
                    <button type="submit" class="${st == 0 ? 'on-a' : ''}"
                            aria-pressed="${st == 0}" <c:if test="${not canModify}">disabled</c:if>>Absent</button>
                  </form>
                </div>
              </div>
            </c:forEach>
          </div>
        </c:otherwise>
      </c:choose>
    </main>
  </div>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
