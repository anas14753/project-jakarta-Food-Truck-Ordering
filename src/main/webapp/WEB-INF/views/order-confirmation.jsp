<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="Order Confirmed" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="confirmation-card" aria-label="Order confirmation">
    <p class="pickup-label">Your pickup number</p>
    <strong class="pickup-number"><c:out value="${order.pickupNumber}" /></strong>
    <p>Current status: <span class="badge badge-${fn:toLowerCase(order.status.name())}"><c:out value="${order.status}" /></span></p>
</section>

<section class="panel" aria-labelledby="order-details-heading">
    <div class="section-heading">
        <h2 id="order-details-heading">Order details</h2>
    </div>
    <div class="table-wrap" role="region" aria-label="Ordered items" tabindex="0">
        <table class="data-table">
            <thead>
                <tr>
                    <th scope="col">Item</th>
                    <th scope="col">Unit price</th>
                    <th scope="col">Quantity</th>
                    <th scope="col">Line total</th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="item" items="${order.items}">
                    <tr>
                        <td><c:out value="${item.itemName}" /></td>
                        <td>$<fmt:formatNumber value="${item.unitPrice}" minFractionDigits="2" maxFractionDigits="2" /></td>
                        <td><c:out value="${item.quantity}" /></td>
                        <td>$<fmt:formatNumber value="${item.lineTotal}" minFractionDigits="2" maxFractionDigits="2" /></td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
    </div>
    <div class="link-row">
        <c:url var="statusUrl" value="/orders/status">
            <c:param name="number" value="${order.pickupNumber}" />
        </c:url>
        <a class="btn btn-primary" href="${statusUrl}">Check your order status</a>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/menu">Back to menu</a>
    </div>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
