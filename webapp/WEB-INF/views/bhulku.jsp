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
  <title>Bhulku Directory — SAMARPIT IRANIWADI</title>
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
          <h1 class="page-title">Bhulku Directory</h1>
          <p class="page-sub">${totalChildren} registered bhulku with personal profiles &amp; attendance history</p>
        </div>
        <c:if test="${currentUser.admin}">
          <button type="button" class="btn" data-act="addC">+ Add Bhulku</button>
        </c:if>
      </div>

      <c:choose>
        <c:when test="${totalChildren == 0}">
          <div class="card empty">
            <h3>No bhulku added yet</h3>
            <p class="meta">Add each bhulku with class, age, hobby, phone, address, and favourite food.</p>
            <c:if test="${currentUser.admin}">
              <button type="button" class="btn" style="margin-top:16px;" data-act="addC">+ Add First Bhulku</button>
            </c:if>
          </div>
        </c:when>
        <c:otherwise>
          <!-- Pure-White Floating Pill Search Bar (Reference Panel 3) -->
          <form method="get" action="${pageContext.request.contextPath}/bhulku" class="search-pill-wrap">
            <label class="sr" for="q">Search bhulku</label>
            <span class="search-pill-icon" aria-hidden="true">🔍</span>
            <input id="q" name="q" type="search" enterkeyhint="search" class="search-pill"
                   placeholder="Search bhulku by name, class, or phone..."
                   value="<c:out value='${searchQuery}'/>">
          </form>

          <div id="kid-list" class="bento-grid-2">
            <c:forEach var="k" items="${children}">
              <article class="card" data-kid-search="<c:out value='${k.name} ${k.cls} ${k.phone}'/>">
                <div class="row">
                  <div style="display:flex; align-items:center; gap:12px; min-width:0;">
                    <span class="user-avatar-initial" style="width:40px; height:40px; border-radius:14px; font-size:16px;">
                      <c:out value="${fn:toUpperCase(fn:substring(k.name, 0, 1))}"/>
                    </span>
                    <div style="min-width:0;">
                      <h3 style="font-size:18px;"><c:out value="${k.name}"/></h3>
                      <c:if test="${not empty k.cls or k.age != null}">
                        <span class="meta" style="font-size:12.5px;">
                          <c:if test="${not empty k.cls}"><c:out value="${k.cls}"/></c:if>
                          <c:if test="${not empty k.cls and k.age != null}"> • </c:if>
                          <c:if test="${k.age != null}">Age ${k.age}</c:if>
                        </span>
                      </c:if>
                    </div>
                  </div>
                  <c:if test="${currentUser.admin}">
                    <button type="button" class="btn ghost sm" data-act="editC"
                            data-id="${k.id}"
                            data-name="<c:out value='${k.name}'/>"
                            data-cls="<c:out value='${k.cls}'/>"
                            data-age="${k.age}"
                            data-hobby="<c:out value='${k.hobby}'/>"
                            data-phone="<c:out value='${k.phone}'/>"
                            data-address="<c:out value='${k.address}'/>"
                            data-food="<c:out value='${k.food}'/>">Edit</button>
                  </c:if>
                </div>

                <div class="kid-meta-grid">
                  <c:if test="${not empty k.phone}">
                    <div class="kid-info-chip">
                      <span class="kid-info-label">Phone</span>
                      <span class="kid-info-val"><a href="tel:<c:out value='${k.cleanTel}'/>"><c:out value="${k.phone}"/></a></span>
                    </div>
                  </c:if>
                  <c:if test="${not empty k.hobby}">
                    <div class="kid-info-chip">
                      <span class="kid-info-label">Hobby</span>
                      <span class="kid-info-val"><c:out value="${k.hobby}"/></span>
                    </div>
                  </c:if>
                  <c:if test="${not empty k.food}">
                    <div class="kid-info-chip">
                      <span class="kid-info-label">Favourite Food</span>
                      <span class="kid-info-val"><c:out value="${k.food}"/></span>
                    </div>
                  </c:if>
                  <c:if test="${not empty k.address}">
                    <div class="kid-info-chip full">
                      <span class="kid-info-label">Address</span>
                      <span class="kid-info-val"><c:out value="${k.address}"/></span>
                    </div>
                  </c:if>
                </div>

                <div style="margin-top:auto; padding-top:8px;">
                  <div class="row">
                    <span class="meta" style="font-size:12.5px;">
                      <c:choose>
                        <c:when test="${k.markedCount > 0}">
                          Present at <strong style="color:var(--ink);">${k.presentCount}</strong> / ${k.markedCount} sabhas
                        </c:when>
                        <c:otherwise>Attendance not marked yet</c:otherwise>
                      </c:choose>
                    </span>
                    <c:if test="${k.markedCount > 0}">
                      <span class="chip" style="padding:2px 9px; font-size:11.5px;">${k.attendancePercent}%</span>
                    </c:if>
                  </div>
                  <div class="progress-track">
                    <div class="progress-fill" style="width:${k.markedCount > 0 ? k.attendancePercent : 0}%;"></div>
                  </div>
                </div>
              </article>
            </c:forEach>
          </div>

          <p id="kid-no-match" class="card empty meta" style="margin-top:14px; display:${empty children ? 'block' : 'none'};">
            No bhulku matches that search.
          </p>
        </c:otherwise>
      </c:choose>
    </main>
  </div>

  <c:if test="${currentUser.admin}">
    <dialog id="child-dialog" closedby="any" aria-labelledby="child-dialog-title">
      <h1 id="child-dialog-title" class="dialog-title">Add New Bhulku</h1>
      <form id="child-form" method="post" action="${pageContext.request.contextPath}/bhulku">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <input type="hidden" name="action" value="save">
        <input type="hidden" id="child-id" name="id" value="">

        <label for="child-name">Name *</label>
        <input id="child-name" name="name" type="text" required autocomplete="off" autofocus>

        <div class="bento-grid-2" style="gap:10px;">
          <div>
            <label for="child-cls">Class / Grade</label>
            <input id="child-cls" name="cls" type="text" autocomplete="off">
          </div>
          <div>
            <label for="child-age">Age</label>
            <input id="child-age" name="age" type="number" min="1" max="25" inputmode="numeric">
          </div>
        </div>

        <label for="child-phone">Phone Number</label>
        <input id="child-phone" name="phone" type="tel" autocomplete="tel">

        <div class="bento-grid-2" style="gap:10px;">
          <div>
            <label for="child-hobby">Hobby</label>
            <input id="child-hobby" name="hobby" type="text" autocomplete="off">
          </div>
          <div>
            <label for="child-food">Favourite Food</label>
            <input id="child-food" name="food" type="text" autocomplete="off">
          </div>
        </div>

        <label for="child-address">Address</label>
        <textarea id="child-address" name="address" rows="2"></textarea>

        <div class="row" style="margin-top: 22px;">
          <span id="child-delete-wrap" style="display:none;">
            <button type="submit" id="child-delete-btn" form="child-delete-form" class="btn danger sm" data-confirm-tap>Delete</button>
          </span>
          <span style="display:flex; gap:8px; margin-left:auto;">
            <button type="button" class="btn ghost" data-close-dialog>Cancel</button>
            <button type="submit" class="btn">Save Bhulku</button>
          </span>
        </div>
      </form>
      <form id="child-delete-form" method="post" action="${pageContext.request.contextPath}/bhulku" style="display:none;">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <input type="hidden" name="action" value="delete">
        <input type="hidden" id="child-delete-id" name="id" value="">
      </form>
    </dialog>
  </c:if>

  <%@ include file="/WEB-INF/views/fragments/nav.jspf" %>
  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
