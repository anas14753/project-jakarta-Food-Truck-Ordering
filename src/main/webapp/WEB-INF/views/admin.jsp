<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Admin - Menu Management" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">Administration</p>
        <h1>Menu Management</h1>
        <p class="lead">Keep categories and menu items up to date. Changes appear on the public menu immediately.</p>
    </div>
</div>

<c:if test="${not empty message}">
    <p class="message" role="status"><c:out value="${message}" /></p>
</c:if>

<section class="admin-section" aria-labelledby="categories-heading">
    <div class="section-heading">
        <h2 id="categories-heading">Categories</h2>
        <a class="btn btn-primary btn-small" href="${pageContext.request.contextPath}/admin/categories/new">New category</a>
    </div>
    <div class="table-wrap" role="region" aria-label="Menu categories" tabindex="0">
        <table class="data-table">
            <thead>
                <tr>
                    <th scope="col">Name</th>
                    <th scope="col">Display order</th>
                    <th scope="col">Actions</th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="category" items="${categories}">
                    <tr>
                        <td><c:out value="${category.name}" /></td>
                        <td><c:out value="${category.displayOrder}" /></td>
                        <td>
                            <a class="btn btn-secondary btn-small" href="${pageContext.request.contextPath}/admin/categories/edit?id=${category.id}">Edit</a>
                        </td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
    </div>
</section>

<section class="admin-section" aria-labelledby="items-heading">
    <div class="section-heading">
        <h2 id="items-heading">Menu items</h2>
        <a class="btn btn-primary btn-small" href="${pageContext.request.contextPath}/admin/items/new">New item</a>
    </div>
    <div class="table-wrap" role="region" aria-label="Menu items" tabindex="0">
        <table class="data-table">
            <thead>
                <tr>
                    <th scope="col">Category</th>
                    <th scope="col">Name</th>
                    <th scope="col">Price</th>
                    <th scope="col">Availability</th>
                    <th scope="col">Actions</th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="item" items="${items}">
                    <tr>
                        <td><c:out value="${item.category.name}" /></td>
                        <td>
                            <strong><c:out value="${item.name}" /></strong>
                            <c:if test="${not empty item.description}">
                                <div class="hint"><c:out value="${item.description}" /></div>
                            </c:if>
                        </td>
                        <td>$<fmt:formatNumber value="${item.price}" minFractionDigits="2" maxFractionDigits="2" /></td>
                        <td>
                            <c:choose>
                                <c:when test="${item.available}">
                                    <span class="badge badge-on">Available</span>
                                </c:when>
                                <c:otherwise>
                                    <span class="badge badge-off">Unavailable</span>
                                </c:otherwise>
                            </c:choose>
                        </td>
                        <td>
                            <div class="row-actions">
                                <a class="btn btn-secondary btn-small" href="${pageContext.request.contextPath}/admin/items/edit?id=${item.id}">Edit</a>
                                <form method="post" action="${pageContext.request.contextPath}/admin/items/availability">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="itemId" value="${item.id}">
                                    <input type="hidden" name="available" value="${item.available ? 'false' : 'true'}">
                                    <button type="submit" class="btn btn-secondary btn-small"><c:out value="${item.available ? 'Disable' : 'Enable'}" /></button>
                                </form>
                                <form method="post" action="${pageContext.request.contextPath}/admin/items/delete">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="itemId" value="${item.id}">
                                    <button type="submit" class="btn btn-danger btn-small">Delete</button>
                                </form>
                            </div>
                        </td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
    </div>
</section>

<p class="hint">
    Items used by past orders are never deleted: they are disabled instead.
    Editing an item&rsquo;s name or price does not change orders that were already placed.
</p>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
