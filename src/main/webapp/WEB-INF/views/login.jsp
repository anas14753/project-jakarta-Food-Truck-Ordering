<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="Staff Login" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="auth-card">
    <p class="eyebrow">Staff access</p>
    <h1>Staff Login</h1>
    <p class="lead">Sign in to open the kitchen dashboard or menu administration.</p>

    <c:if test="${not empty message}">
        <p class="message" role="status"><c:out value="${message}" /></p>
    </c:if>
    <c:if test="${not empty error}">
        <p class="message error" role="alert"><c:out value="${error}" /></p>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/login" class="form-stack">
        <input type="hidden" name="csrfToken" value="${csrfToken}">
        <div class="form-field">
            <label for="username">Username</label>
            <input type="text" id="username" name="username" required maxlength="50"
                   autocomplete="username" value="${fn:escapeXml(username)}">
        </div>
        <div class="form-field">
            <label for="password">Password</label>
            <input type="password" id="password" name="password" required
                   autocomplete="current-password">
        </div>
        <div class="form-actions">
            <button type="submit" class="btn btn-primary btn-large">Log in</button>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
