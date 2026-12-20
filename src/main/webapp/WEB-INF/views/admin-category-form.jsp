<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="${empty categoryId ? 'New Category' : 'Edit Category'}" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="form-card">
    <p class="eyebrow">Menu management</p>
    <h1>
        <c:choose>
            <c:when test="${empty categoryId}">New Category</c:when>
            <c:otherwise>Edit Category</c:otherwise>
        </c:choose>
    </h1>
    <p class="lead">Categories group menu items in display order on the public menu.</p>

    <form method="post" action="${formAction}" class="form-stack">
        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
        <c:if test="${not empty categoryId}">
            <input type="hidden" name="id" value="${categoryId}">
        </c:if>

        <div class="form-field">
            <label for="name">Name</label>
            <input type="text" id="name" name="name" maxlength="80" required
                   value="${fn:escapeXml(name)}" aria-invalid="${not empty errors.name}">
            <c:if test="${not empty errors.name}">
                <p class="error" role="alert"><c:out value="${errors.name}" /></p>
            </c:if>
        </div>

        <div class="form-field">
            <label for="displayOrder">Display order</label>
            <input type="number" id="displayOrder" name="displayOrder" min="0" required
                   value="${fn:escapeXml(displayOrder)}" aria-invalid="${not empty errors.displayOrder}">
            <c:if test="${not empty errors.displayOrder}">
                <p class="error" role="alert"><c:out value="${errors.displayOrder}" /></p>
            </c:if>
            <p class="hint">Lower numbers appear first on the public menu.</p>
        </div>

        <div class="form-actions">
            <button type="submit" class="btn btn-primary">Save category</button>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin">Cancel</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
