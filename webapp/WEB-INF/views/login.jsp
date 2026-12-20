<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="color-scheme" content="dark">
  <meta name="theme-color" content="#0a0d14">
  <title>Sign In — SAMARPIT IRANIWADI</title>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700&family=Space+Grotesk:wght@600;700&display=swap">
  <link rel="icon" href="${pageContext.request.contextPath}/assets/img/icon-192.png">
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/styles.css?v=20261220b">
</head>
<body>
  <%@ include file="/WEB-INF/views/fragments/header.jspf" %>

  <main class="login-shell">
    <section class="login-showcase" aria-label="Authentication">
      <div class="login-hero">
        <span class="login-hero-tag">
          <span class="live-dot" aria-hidden="true"></span>
          <span>Samarpit Iraniwadi Mandal</span>
        </span>

        <div>
          <h1>Sabha &amp; <span>Bhulku</span> Register</h1>
          <p>
            Track weekly sabha schedules, mark one-tap attendance, manage bhulku profiles, and review live 24-hour audit logs from one unified dashboard.
          </p>
        </div>

        <div class="feature-pills">
          <div class="feature-pill"><span>📅</span><span>Sabha Schedule</span></div>
          <div class="feature-pill"><span>✅</span><span>Locked Attendance</span></div>
          <div class="feature-pill"><span>🧒</span><span>Bhulku Directory</span></div>
          <div class="feature-pill"><span>🛡️</span><span>Admin Controls</span></div>
        </div>
      </div>

      <div class="login-form-pane">
        <div class="card-light">
          <div style="margin-bottom: 16px;">
            <h2 style="font-size: 24px; color: var(--light-ink); margin: 0 0 4px;">
              ${authMode == 'register' ? 'Create Account' : 'Welcome Back'}
            </h2>
            <p class="meta" style="margin: 0; font-size: 13.5px;">
              ${authMode == 'register' ? 'Register to view mandal records or request admin access.' : 'Sign in to manage sabhas, attendance, and bhulku records.'}
            </p>
          </div>

          <div class="pages" role="navigation" aria-label="Authentication mode" style="margin-bottom: 16px;">
            <a href="${pageContext.request.contextPath}/login" <c:if test="${authMode != 'register'}">aria-current="true"</c:if>>Sign In</a>
            <a href="${pageContext.request.contextPath}/register" <c:if test="${authMode == 'register'}">aria-current="true"</c:if>>Create Account</a>
          </div>

          <c:if test="${not empty errorMsg}">
            <div class="alert-error" role="alert"><c:out value="${errorMsg}"/></div>
          </c:if>

          <a href="${pageContext.request.contextPath}/auth/google" class="btn btn-google">
            <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
              <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.8-2.4 3.65v3h3.86c2.26-2.09 3.685-5.17 3.685-9.09z"/>
              <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.86-3c-1.08.72-2.45 1.16-4.07 1.16-3.13 0-5.78-2.11-6.73-4.96H1.29v3.09C3.26 21.3 7.37 24 12 24z"/>
              <path fill="#FBBC05" d="M5.27 14.29c-.25-.72-.38-1.49-.38-2.29s.14-1.57.38-2.29V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.98-3.09z"/>
              <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.37 0 3.26 2.7 1.29 6.62l3.98 3.09c.95-2.85 3.6-4.96 6.73-4.96z"/>
            </svg>
            <span>Continue with Google</span>
          </a>

          <div class="auth-divider"><span>or with email</span></div>

          <c:choose>
            <c:when test="${authMode == 'register'}">
              <form method="post" action="${pageContext.request.contextPath}/register">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">

                <label for="reg-name">Full Name</label>
                <input id="reg-name" name="name" type="text" autocomplete="name" enterkeyhint="next"
                       value="<c:out value='${formName}'/>" placeholder="Your full name" required autofocus>

                <label for="reg-email">Email Address</label>
                <input id="reg-email" name="email" type="email" autocomplete="username" spellcheck="false"
                       enterkeyhint="next" value="<c:out value='${formEmail}'/>" placeholder="karyakar@gmail.com" required>

                <label for="reg-password">Password (min 6 characters)</label>
                <div class="password-wrap">
                  <input id="reg-password" name="password" type="password" autocomplete="new-password"
                         minlength="6" enterkeyhint="done" required>
                  <button type="button" class="password-toggle" data-toggle-password="reg-password" aria-pressed="false">Show</button>
                </div>

                <button type="submit" class="btn" style="width: 100%; margin-top: 20px; padding: 13px 20px; font-size: 15.5px;">
                  Create Account
                </button>
              </form>
            </c:when>
            <c:otherwise>
              <form method="post" action="${pageContext.request.contextPath}/login">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">

                <label for="login-email">Email Address</label>
                <input id="login-email" name="email" type="email" autocomplete="username" spellcheck="false"
                       enterkeyhint="next" value="<c:out value='${formEmail}'/>" placeholder="ulludabang@gmail.com" required autofocus>

                <label for="login-password">Password</label>
                <div class="password-wrap">
                  <input id="login-password" name="password" type="password" autocomplete="current-password"
                         enterkeyhint="done" required>
                  <button type="button" class="password-toggle" data-toggle-password="login-password" aria-pressed="false">Show</button>
                </div>

                <button type="submit" class="btn" style="width: 100%; margin-top: 20px; padding: 13px 20px; font-size: 15.5px;">
                  Sign In
                </button>
              </form>
            </c:otherwise>
          </c:choose>

          <p class="meta" style="margin: 16px 0 0; text-align: center; font-size: 12px;">
            🔒 Protected with jBCrypt, Google OAuth 2.0 &amp; CSRF Tokens
          </p>
          <p class="meta" style="margin: 8px 0 0; text-align: center; font-size: 12px;">
            <a href="${pageContext.request.contextPath}/privacy" style="color: var(--orange); text-decoration: none; font-weight: 600;">Privacy Policy</a>
            &nbsp;·&nbsp;
            <a href="${pageContext.request.contextPath}/terms" style="color: var(--orange); text-decoration: none; font-weight: 600;">Terms of Service</a>
          </p>
        </div>
      </div>
    </section>
  </main>

  <script src="${pageContext.request.contextPath}/assets/js/app.js?v=20261220b"></script>
</body>
</html>
