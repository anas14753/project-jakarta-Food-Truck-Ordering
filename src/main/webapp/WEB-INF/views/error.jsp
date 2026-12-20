<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${errorStatus} - ${errorMessage}" />
<c:set var="hideSessionNav" value="${true}" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="error-card" role="alert">
    <p class="eyebrow">Request error</p>
    <p class="error-code"><c:out value="${errorStatus}" /></p>
    <h1><c:out value="${errorMessage}" /></h1>
    <p class="lead">The request could not be completed. You can return to the home page or open the menu.</p>
    <div class="link-row">
        <a class="btn btn-primary" href="${pageContext.request.contextPath}/">Go to home page</a>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/menu">Open the menu</a>
    </div>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
