<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="light dark">
  <meta name="theme-color" content="#ec7a0c">
  <title>Attendance — SAMARPIT IRANIWADI</title>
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

      <h2 style="margin-top: 14px;">Attendance</h2>

      <c:choose>
        <c:when test="${empty sabhas or empty children}">
          <div class="card empty">
            <h3>Nothing to mark yet</h3>
            <p class="meta">Add at least one bhulku and one sabha to mark attendance.</p>
          </div>
        </c:when>
        <c:otherwise>
          <c:set var="isLocked" value="${selectedSabha.past}"/>
          <c:set var="canModify" value="${currentUser.admin and not isLocked}"/>

          <form method="get" action="${pageContext.request.contextPath}/attendance">
            <label for="sel">Select Sabha</label>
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

          <div class="row" style="margin: 14px 0;">
            <span class="meta">
              <strong>${presentCount}</strong> present, <strong>${absentCount}</strong> absent, <strong>${unmarkedCount}</strong> not marked
            </span>
            <c:if test="${canModify}">
              <form method="post" action="${pageContext.request.contextPath}/attendance" class="inline-form">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                <input type="hidden" name="action" value="allPresent">
                <input type="hidden" name="sabhaId" value="${selectedSabha.id}">
                <button type="submit" class="btn ghost sm">Mark All Present</button>
              </form>
            </c:if>
          </div>

          <c:forEach var="k" items="${children}">
            <c:set var="st" value="${attMap[k.id]}"/>
            <div class="card row" style="padding: 12px 16px;">
              <span>
                <strong><c:out value="${k.name}"/></strong>
                <c:if test="${not empty k.cls}">
                  <br><span class="meta"><c:out value="${k.cls}"/></span>
                </c:if>
              </span>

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
        </c:otherwise>
      </c:choose>
    </main>
  </div>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
