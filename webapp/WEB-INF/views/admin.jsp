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
  <title>Administrator Management — SAMARPIT IRANIWADI</title>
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
      <div class="page-head">
        <div>
          <h1 class="page-title">🛡️ Administrator Management</h1>
          <p class="page-sub">Approve allowance requests, pre-authorize karyakars, and manage roles</p>
        </div>
        <a href="${pageContext.request.contextPath}/sabhas" class="btn ghost sm">← Back to Sabhas</a>
      </div>

      <!-- Direct Add / Pre-Approve Admin (Orange Frame + Pure White Input) -->
      <section class="orange-frame" aria-label="Pre-approve administrator">
        <div class="orange-frame-header">
          <span>➕ Quick Promote or Pre-Approve Admin</span>
          <span class="chip solid">${fn:length(currentAdmins)} Active Admins</span>
        </div>
        <div class="orange-frame-inner">
          <form method="post" action="${pageContext.request.contextPath}/admin" class="row" style="gap:10px; flex-wrap:wrap;">
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
            <input type="hidden" name="action" value="direct-add">
            <label class="sr" for="direct_admin_email">Administrator Email</label>
            <input id="direct_admin_email" name="email" type="email" spellcheck="false"
                   placeholder="karyakar@gmail.com" required style="flex:1; min-width:220px;">
            <button type="submit" class="btn" style="white-space:nowrap;">Approve as Admin</button>
          </form>
        </div>
      </section>

      <div class="bento-grid-2">
        <!-- Pending Allowance Requests -->
        <section class="card">
          <div class="row" style="margin-bottom:14px;">
            <h2 style="font-size:18px;">⏳ Pending Requests</h2>
            <span class="chip">${fn:length(pendingUsers)}</span>
          </div>
          <c:choose>
            <c:when test="${empty pendingUsers}">
              <div class="empty" style="padding:28px 12px;">
                <p class="meta" style="margin:0;">No pending admin requests.<br>When a viewer manually requests administrator access, it will appear here.</p>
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
                        <span class="meta" style="font-size:12px; color:#ff9c47; display:block;">"<c:out value="${u.requestNote}"/>"</span>
                      </c:if>
                    </div>
                  </div>
                  <div style="display:flex; gap:6px; flex-shrink:0;">
                    <form method="post" action="${pageContext.request.contextPath}/admin" class="inline-form">
                      <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                      <input type="hidden" name="action" value="approve">
                      <input type="hidden" name="email" value="<c:out value='${u.email}'/>">
                      <button type="submit" class="btn-approve">Approve</button>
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
        </section>

        <!-- Current Administrators -->
        <section class="card">
          <div class="row" style="margin-bottom:14px;">
            <h2 style="font-size:18px;">👑 Current Administrators</h2>
            <span class="chip ok">${fn:length(currentAdmins)}</span>
          </div>
          <c:forEach var="a" items="${currentAdmins}" varStatus="loop">
            <c:set var="isMaster" value="${fn:toLowerCase(a.email) == fn:toLowerCase(masterAdminEmail)}"/>
            <c:set var="isSelf" value="${fn:toLowerCase(a.email) == fn:toLowerCase(currentUser.email)}"/>
            <div class="row" style="padding:12px 0; ${not loop.last ? 'border-bottom:1px solid var(--border);' : ''}">
              <div style="display:flex; align-items:center; gap:10px; min-width:0;">
                <c:choose>
                  <c:when test="${not empty a.avatarUrl}">
                    <img src="<c:out value='${a.avatarUrl}'/>" alt="<c:out value='${a.name}'/>" class="user-avatar" referrerpolicy="no-referrer">
                  </c:when>
                  <c:otherwise>
                    <span class="user-avatar-initial"><c:out value="${a.initial}"/></span>
                  </c:otherwise>
                </c:choose>
                <div style="min-width:0;">
                  <strong><c:out value="${a.name}"/></strong>
                  <c:if test="${isMaster}">
                    <span class="chip" style="font-size:10.5px; padding:1px 7px; margin-left:4px;">Master</span>
                  </c:if>
                  <br>
                  <span class="meta" style="font-size:12px;"><c:out value="${a.email}"/></span>
                </div>
              </div>
              <c:if test="${not isMaster and not isSelf}">
                <form method="post" action="${pageContext.request.contextPath}/admin" class="inline-form"
                      data-confirm="Remove admin permissions from ${fn:escapeXml(a.email)}?">
                  <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                  <input type="hidden" name="action" value="revoke">
                  <input type="hidden" name="email" value="<c:out value='${a.email}'/>">
                  <button type="submit" class="btn danger sm">Demote</button>
                </form>
              </c:if>
            </div>
          </c:forEach>
        </section>
      </div>
    </main>
  </div>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
