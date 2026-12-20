<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="dark">
  <meta name="theme-color" content="#0a0d14">
  <title>Activity Audit Logs — SAMARPIT IRANIWADI</title>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700&family=Space+Grotesk:wght@600;700&display=swap">
  <link rel="icon" href="${pageContext.request.contextPath}/assets/img/icon-192.png">
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/styles.css?v=20261220b">
</head>
<body>
  <%@ include file="/WEB-INF/views/fragments/header.jspf" %>

  <div class="wrap wrap-narrow">
    <main>
      <div class="page-head">
        <div>
          <div style="display:flex; align-items:center; gap:10px; flex-wrap:wrap;">
            <h1 class="page-title">${currentUser.admin ? 'Activity Audit Logs' : 'Sabha Updates'}</h1>
            <span class="chip">⏳ Rolling 24h</span>
          </div>
          <p class="page-sub">
            <c:choose>
              <c:when test="${currentUser.admin}">
                All recent mandal actions • Logs automatically purge after 24 hours
              </c:when>
              <c:otherwise>
                Recent sabha schedule announcements &amp; updates • Rolling 24 hours
              </c:otherwise>
            </c:choose>
          </p>
        </div>
        <div style="display:flex; gap:8px;">
          <a href="${pageContext.request.contextPath}/logs" class="btn ghost sm">↻ Refresh</a>
          <c:if test="${currentUser.admin and not empty activityLogs}">
            <form method="post" action="${pageContext.request.contextPath}/logs" class="inline-form"
                  data-confirm="Are you sure you want to empty all activity logs?">
              <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
              <input type="hidden" name="action" value="clear">
              <button type="submit" class="btn danger sm">Clear Logs</button>
            </form>
          </c:if>
        </div>
      </div>

      <c:choose>
        <c:when test="${empty activityLogs}">
          <div class="card empty">
            <h3>${currentUser.admin ? 'No activity logs recorded' : 'No recent sabha updates'}</h3>
            <p class="meta">
              ${currentUser.admin ? 'Actions such as creating sabhas, adding bhulkus, and marking attendance appear here.' : 'When admins schedule, update, or conclude a sabha, updates appear here.'}
            </p>
          </div>
        </c:when>
        <c:otherwise>
          <c:forEach var="log" items="${activityLogs}">
            <div class="log-card">
              <div class="log-avatar-placeholder"><c:out value="${log.initial}"/></div>
              <div class="log-body">
                <div class="log-action-text"><c:out value="${log.action}"/></div>
                <c:if test="${not empty log.details}">
                  <div class="meta" style="font-size:13px; margin-bottom:6px; color:#cbd5e6;"><c:out value="${log.details}"/></div>
                </c:if>
                <div class="log-meta-line">
                  <span><strong style="color:var(--ink);"><c:out value="${log.displayName}"/></strong> (<c:out value="${log.userEmail}"/>)</span>
                  <span>•</span>
                  <span style="color:#ff9c47; font-weight:600;"><c:out value="${log.timeAgo}"/></span>
                </div>
              </div>
            </div>
          </c:forEach>
        </c:otherwise>
      </c:choose>
    </main>
  </div>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
