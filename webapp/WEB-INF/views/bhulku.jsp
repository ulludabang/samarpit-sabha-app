<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="light dark">
  <meta name="theme-color" content="#ec7a0c">
  <title>Bhulku Directory — SAMARPIT IRANIWADI</title>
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
        <h2 style="margin: 0;">Bhulku Directory</h2>
        <c:if test="${currentUser.admin}">
          <button type="button" class="btn" data-act="addC">+ Add Bhulku</button>
        </c:if>
      </div>

      <c:choose>
        <c:when test="${totalChildren == 0}">
          <div style="margin-top: 14px;"></div>
          <div class="card empty">
            <h3>No bhulku yet</h3>
            <p class="meta">Add each bhulku with class, hobby, age, phone, address and favourite food.</p>
          </div>
        </c:when>
        <c:otherwise>
          <form method="get" action="${pageContext.request.contextPath}/bhulku">
            <label class="sr" for="q">Search bhulku</label>
            <input id="q" name="q" type="search" enterkeyhint="search"
                   placeholder="Search by name, class or phone..."
                   value="<c:out value='${searchQuery}'/>" style="margin: 14px 0;">
          </form>

          <div id="kid-list">
            <c:forEach var="k" items="${children}">
              <article class="card" data-kid-search="<c:out value='${k.name} ${k.cls} ${k.phone}'/>">
                <div class="row">
                  <h3><c:out value="${k.name}"/></h3>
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
                <dl>
                  <c:if test="${not empty k.cls}"><dt>Class</dt><dd><c:out value="${k.cls}"/></dd></c:if>
                  <c:if test="${k.age != null}"><dt>Age</dt><dd>${k.age}</dd></c:if>
                  <c:if test="${not empty k.hobby}"><dt>Hobby</dt><dd><c:out value="${k.hobby}"/></dd></c:if>
                  <c:if test="${not empty k.phone}">
                    <dt>Phone</dt>
                    <dd><a href="tel:<c:out value='${k.cleanTel}'/>"><c:out value="${k.phone}"/></a></dd>
                  </c:if>
                  <c:if test="${not empty k.address}"><dt>Address</dt><dd><c:out value="${k.address}"/></dd></c:if>
                  <c:if test="${not empty k.food}"><dt>Favourite food</dt><dd><c:out value="${k.food}"/></dd></c:if>
                </dl>
                <div class="meta" style="border-top: 1px dashed var(--line); padding-top: 8px; margin-top: 8px;">
                  <c:choose>
                    <c:when test="${k.markedCount > 0}">
                      Present at <strong>${k.presentCount}</strong> of <strong>${k.markedCount}</strong> sabhas (${k.attendancePercent}%)
                    </c:when>
                    <c:otherwise>Attendance not marked yet</c:otherwise>
                  </c:choose>
                </div>
              </article>
            </c:forEach>
          </div>

          <p id="kid-no-match" class="meta" style="text-align:center; padding:20px; display:${empty children ? 'block' : 'none'};">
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

        <label for="child-cls">Class / Grade</label>
        <input id="child-cls" name="cls" type="text" autocomplete="off">

        <label for="child-age">Age</label>
        <input id="child-age" name="age" type="number" min="1" max="25" inputmode="numeric">

        <label for="child-hobby">Hobby</label>
        <input id="child-hobby" name="hobby" type="text" autocomplete="off">

        <label for="child-phone">Phone Number</label>
        <input id="child-phone" name="phone" type="tel" autocomplete="tel">

        <label for="child-address">Address</label>
        <textarea id="child-address" name="address" rows="2"></textarea>

        <label for="child-food">Favourite Food</label>
        <input id="child-food" name="food" type="text" autocomplete="off">

        <div class="row" style="margin-top: 22px;">
          <span id="child-delete-wrap" style="display:none;">
            <button type="submit" id="child-delete-btn" form="child-delete-form" class="btn ghost danger" data-confirm-tap>Delete</button>
          </span>
          <span style="display:flex; gap:8px; margin-left:auto;">
            <button type="button" class="btn ghost" data-close-dialog>Cancel</button>
            <button type="submit" class="btn">Save</button>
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
  <script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
