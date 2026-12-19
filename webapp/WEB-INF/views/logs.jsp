<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="light dark">
  <meta name="theme-color" content="#ec7a0c">
  <title>Activity Audit Logs — SAMARPIT IRANIWADI</title>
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
      <div class="row" style="margin-top:14px; align-items:flex-start; flex-wrap:wrap;">
        <div>
          <div style="display:flex; align-items:center; gap:8px;">
            <h2 style="margin:0;">Activity Audit Logs</h2>
            <span class="chip" style="font-size:11px; padding:2px 8px;">⏳ Rolling 24h</span>
          </div>
          <p class="sub" style="margin:4px 0 0;">Recent actions across the mandal • Logs automatically purge after 24 hours</p>
        </div>
        <div style="display:flex; gap:8px;">
          <a href="${pageContext.request.contextPath}/logs" class="btn ghost sm">Refresh</a>
          <c:if test="${currentUser.admin and not empty activityLogs}">
            <form method="post" action="${pageContext.request.contextPath}/logs" class="inline-form"
                  data-confirm="Are you sure you want to empty all activity logs?">
              <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
              <input type="hidden" name="action" value="clear">
              <button type="submit" class="btn ghost sm danger">Clear Logs</button>
            </form>
          </c:if>
        </div>
      </div>

      <div style="margin-top:16px;"></div>

      <c:choose>
        <c:when test="${empty activityLogs}">
          <div class="card empty">
            <h3>No activity logs recorded</h3>
            <p class="meta">Actions such as creating sabhas, adding bhulkus, and marking attendance will appear here.</p>
          </div>
        </c:when>
        <c:otherwise>
          <c:forEach var="log" items="${activityLogs}">
            <div class="log-card">
              <div class="log-avatar-placeholder"><c:out value="${log.initial}"/></div>
              <div class="log-body">
                <div class="log-action-text"><c:out value="${log.action}"/></div>
                <c:if test="${not empty log.details}">
                  <div class="meta" style="font-size:13px; margin-bottom:4px;"><c:out value="${log.details}"/></div>
                </c:if>
                <div class="log-meta-line">
                  <span><strong><c:out value="${log.displayName}"/></strong> (<c:out value="${log.userEmail}"/>)</span>
                  <span>•</span>
                  <span><c:out value="${log.timeAgo}"/></span>
                </div>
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
