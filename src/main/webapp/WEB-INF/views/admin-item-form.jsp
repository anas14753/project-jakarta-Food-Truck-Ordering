<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="${empty itemId ? 'New Menu Item' : 'Edit Menu Item'}" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="form-card">
    <p class="eyebrow">Menu management</p>
    <h1>
        <c:choose>
            <c:when test="${empty itemId}">New Menu Item</c:when>
            <c:otherwise>Edit Menu Item</c:otherwise>
        </c:choose>
    </h1>
    <p class="lead">Set the category, price and availability for this menu item.</p>

    <form method="post" action="${formAction}" class="form-stack">
        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
        <c:if test="${not empty itemId}">
            <input type="hidden" name="id" value="${itemId}">
        </c:if>

        <div class="form-field">
            <label for="categoryId">Category</label>
            <select id="categoryId" name="categoryId" required aria-invalid="${not empty errors.categoryId}">
                <option value="">Choose a category</option>
                <c:forEach var="category" items="${categories}">
                    <option value="${category.id}" ${category.id == categoryId ? 'selected' : ''}>
                        <c:out value="${category.name}" />
                    </option>
                </c:forEach>
            </select>
            <c:if test="${not empty errors.categoryId}">
                <p class="error" role="alert"><c:out value="${errors.categoryId}" /></p>
            </c:if>
        </div>

        <div class="form-field">
            <label for="name">Name</label>
            <input type="text" id="name" name="name" maxlength="100" required
                   value="${fn:escapeXml(name)}" aria-invalid="${not empty errors.name}">
            <c:if test="${not empty errors.name}">
                <p class="error" role="alert"><c:out value="${errors.name}" /></p>
            </c:if>
        </div>

        <div class="form-field">
            <label for="description">Description</label>
            <textarea id="description" name="description" maxlength="255" aria-invalid="${not empty errors.description}"><c:out value="${description}" /></textarea>
            <c:if test="${not empty errors.description}">
                <p class="error" role="alert"><c:out value="${errors.description}" /></p>
            </c:if>
        </div>

        <div class="form-field">
            <label for="price">Price</label>
            <input type="text" id="price" name="price" inputmode="decimal" required
                   placeholder="8.50" value="${fn:escapeXml(price)}" aria-invalid="${not empty errors.price}">
            <c:if test="${not empty errors.price}">
                <p class="error" role="alert"><c:out value="${errors.price}" /></p>
            </c:if>
            <p class="hint">Use at least 0.01 and at most 2 decimal places.</p>
        </div>

        <div class="checkbox-field">
            <input type="checkbox" id="available" name="available" value="true"
                   ${available ? 'checked' : ''}>
            <label for="available">Available on the public menu</label>
        </div>

        <div class="form-actions">
            <button type="submit" class="btn btn-primary">Save item</button>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin">Cancel</a>
        </div>
    </form>
</div>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
