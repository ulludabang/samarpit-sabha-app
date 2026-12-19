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
  <title>Administrator Management — SAMARPIT IRANIWADI</title>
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
      <div class="row" style="margin-top:14px;">
        <h2 style="margin:0;">🛡️ Administrator Management</h2>
        <a href="${pageContext.request.contextPath}/sabhas" class="btn ghost sm">← Back</a>
      </div>
      <p class="meta" style="margin:6px 0 16px;">
        Manage allowance requests and administrators for Samarpit Iraniwadi.
      </p>

      <h3 style="font-size:16px; margin:16px 0 8px;">⏳ Pending Allowance Requests (${fn:length(pendingUsers)})</h3>
      <c:choose>
        <c:when test="${empty pendingUsers}">
          <div class="card" style="padding:16px; text-align:center;">
            <p class="meta" style="margin:0;">No pending allowance requests.<br>When someone new registers, their request will automatically appear here.</p>
          </div>
        </c:when>
        <c:otherwise>
          <c:forEach var="u" items="${pendingUsers}">
            <div class="pending-user-card">
              <div style="display:flex; align-items:center; gap:10px; min-width:0; flex:1;">
                <c:choose>
                  <c:when test="${not empty u.avatarUrl}">
                    <img src="<c:out value='${u.avatarUrl}'/>" alt="<c:out value='${u.name}'/>" class="user-avatar" referrerpolicy="no-referrer">
                  </c:when>
                  <c:otherwise>
                    <span class="user-avatar-initial"><c:out value="${u.initial}"/></span>
                  </c:otherwise>
                </c:choose>
                <div style="min-width:0;">
                  <strong style="display:block;"><c:out value="${u.name}"/></strong>
                  <span class="meta" style="font-size:12px; display:block;"><c:out value="${u.email}"/></span>
                  <c:if test="${not empty u.requestNote}">
                    <span class="meta" style="font-size:12px; display:block;">Note: "<c:out value="${u.requestNote}"/>"</span>
                  </c:if>
                </div>
              </div>
              <div style="display:flex; gap:6px; flex-shrink:0;">
                <form method="post" action="${pageContext.request.contextPath}/admin" class="inline-form">
                  <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                  <input type="hidden" name="action" value="approve">
                  <input type="hidden" name="email" value="<c:out value='${u.email}'/>">
                  <button type="submit" class="btn btn-approve">Approve Admin</button>
                </form>
                <form method="post" action="${pageContext.request.contextPath}/admin" class="inline-form">
                  <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                  <input type="hidden" name="action" value="dismiss">
                  <input type="hidden" name="email" value="<c:out value='${u.email}'/>">
                  <button type="submit" class="btn ghost sm">Dismiss</button>
                </form>
              </div>
            </div>
          </c:forEach>
        </c:otherwise>
      </c:choose>

      <h3 style="font-size:16px; margin:20px 0 8px;">👑 Current Administrators</h3>
      <div class="card" style="padding:8px 14px;">
        <c:forEach var="a" items="${currentAdmins}" varStatus="loop">
          <c:set var="isMaster" value="${fn:toLowerCase(a.email) == fn:toLowerCase(masterAdminEmail)}"/>
          <c:set var="isSelf" value="${fn:toLowerCase(a.email) == fn:toLowerCase(currentUser.email)}"/>
          <div class="row" style="padding:10px 0; ${not loop.last ? 'border-bottom:1px solid var(--line);' : ''}">
            <div>
              <strong><c:out value="${a.name}"/></strong>
              <c:if test="${isMaster}">
                <span class="chip" style="font-size:11px; padding:1px 6px; margin-left:4px;">Master Admin</span>
              </c:if>
              <br>
              <span class="meta" style="font-size:12px;"><c:out value="${a.email}"/></span>
            </div>
            <c:if test="${not isMaster and not isSelf}">
              <form method="post" action="${pageContext.request.contextPath}/admin" class="inline-form"
                    data-confirm="Remove admin permissions from ${fn:escapeXml(a.email)}?">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                <input type="hidden" name="action" value="revoke">
                <input type="hidden" name="email" value="<c:out value='${a.email}'/>">
                <button type="submit" class="btn ghost sm danger">Demote</button>
              </form>
            </c:if>
          </div>
        </c:forEach>
      </div>

      <h3 style="font-size:16px; margin:20px 0 8px;">➕ Add / Pre-Approve Administrator by Email</h3>
      <form method="post" action="${pageContext.request.contextPath}/admin" class="row" style="gap:8px;">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <input type="hidden" name="action" value="direct-add">
        <label class="sr" for="direct_admin_email">Administrator Email</label>
        <input id="direct_admin_email" name="email" type="email" spellcheck="false"
               placeholder="karyakar@gmail.com" required style="flex:1;">
        <button type="submit" class="btn sm" style="white-space:nowrap;">Add Admin</button>
      </form>
    </main>
  </div>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
