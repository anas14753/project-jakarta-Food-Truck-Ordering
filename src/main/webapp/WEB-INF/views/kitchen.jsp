<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ft" uri="http://foodtruck.example/functions" %>
<c:set var="pageTitle" value="Kitchen Dashboard" />
<c:set var="metaRefresh" value="15" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">Staff workspace</p>
        <h1>Kitchen Dashboard</h1>
        <p class="lead">Active orders, oldest first. Update each order as it moves through the kitchen.</p>
    </div>
</div>

<c:if test="${not empty message}">
    <p class="message" role="status"><c:out value="${message}" /></p>
</c:if>

<c:choose>
    <c:when test="${empty orders}">
        <div class="empty-state">
            <p>No active orders right now.</p>
        </div>
    </c:when>
    <c:otherwise>
        <div class="table-wrap" role="region" aria-label="Active kitchen orders" tabindex="0">
            <table class="data-table kitchen-table">
                <thead>
                    <tr>
                        <th scope="col">Pickup</th>
                        <th scope="col">Placed</th>
                        <th scope="col">Customer</th>
                        <th scope="col">Items</th>
                        <th scope="col">Total</th>
                        <th scope="col">Status</th>
                        <th scope="col">Actions</th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="order" items="${orders}">
                        <tr>
                            <td><c:out value="${order.pickupNumber}" /></td>
                            <td><c:out value="${order.placedAt}" /></td>
                            <td>
                                <c:choose>
                                    <c:when test="${empty order.customerName}">Guest</c:when>
                                    <c:otherwise><c:out value="${order.customerName}" /></c:otherwise>
                                </c:choose>
                            </td>
                            <td>
                                <ul class="order-items">
                                    <c:forEach var="item" items="${order.items}">
                                        <li class="kitchen-item">
                                            <img class="kitchen-thumb" src="${pageContext.request.contextPath}${ft:imagePath(item.itemName, pageContext.servletContext)}" alt="${fn:escapeXml(item.itemName)}" width="800" height="600" loading="lazy">
                                            <span><c:out value="${item.itemName}" /> &times; <c:out value="${item.quantity}" /></span>
                                        </li>
                                    </c:forEach>
                                </ul>
                            </td>
                            <td>$<fmt:formatNumber value="${order.totalAmount}" minFractionDigits="2" maxFractionDigits="2" /></td>
                            <td class="status-cell">
                                <span class="badge badge-${fn:toLowerCase(order.status.name())}"><c:out value="${order.status}" /></span>
                            </td>
                            <td>
                                <div class="order-actions">
                                    <c:forEach var="action" items="${order.actions}">
                                        <c:set var="actionClass" value="${action.target.name() == 'CANCELLED' ? 'btn-danger' : 'btn-primary'}" />
                                        <form method="post" action="${pageContext.request.contextPath}/kitchen">
                                            <input type="hidden" name="orderId" value="${order.id}">
                                            <input type="hidden" name="targetStatus" value="${action.target}">
                                            <input type="hidden" name="version" value="${order.version}">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <button type="submit" class="btn btn-small ${actionClass}"><c:out value="${action.label}" /></button>
                                        </form>
                                    </c:forEach>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </div>
    </c:otherwise>
</c:choose>
<p class="hint">Oldest orders first. The queue refreshes automatically every 15 seconds.</p>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
