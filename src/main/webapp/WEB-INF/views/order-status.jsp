<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="Order Status" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">Track your order</p>
        <h1>Order Status</h1>
        <p class="lead">Enter your pickup number to see where your order is in the kitchen.</p>
    </div>
</div>

<section class="lookup-card" aria-labelledby="lookup-heading">
    <div class="section-heading">
        <h2 id="lookup-heading">Find your order</h2>
    </div>
    <form method="get" action="${pageContext.request.contextPath}/orders/status" class="lookup-form">
        <div class="form-field">
            <label for="number">Pickup number</label>
            <input type="text" id="number" name="number" maxlength="20"
                   value="<c:out value='${number}' />" placeholder="P-0001">
        </div>
        <button type="submit" class="btn btn-primary">Check Status</button>
    </form>
</section>

<c:if test="${not empty error}">
    <p class="message error" role="alert"><c:out value="${error}" /></p>
</c:if>

<c:if test="${not empty order}">
    <section class="summary-card" aria-label="Order summary">
        <div class="summary-header">
            <p class="summary-meta">
                <span>Pickup number: <strong><c:out value="${order.pickupNumber}" /></strong></span>
                <span>Current status: <span class="badge badge-${fn:toLowerCase(order.status.name())}"><c:out value="${order.status}" /></span></span>
            </p>
        </div>

        <c:choose>
            <c:when test="${order.status.name() != 'CANCELLED'}">
                <c:set var="receivedStepClass" value="${order.status.name() == 'RECEIVED' ? 'is-current' : 'is-complete'}" />
                <c:set var="preparingStepClass" value="${order.status.name() == 'PREPARING' ? 'is-current' : (order.status.name() == 'READY' || order.status.name() == 'COLLECTED' ? 'is-complete' : '')}" />
                <c:set var="readyStepClass" value="${order.status.name() == 'READY' ? 'is-current' : (order.status.name() == 'COLLECTED' ? 'is-complete' : '')}" />
                <c:set var="collectedStepClass" value="${order.status.name() == 'COLLECTED' ? 'is-current' : ''}" />
                <ol class="status-steps" aria-label="Order progress">
                    <li class="status-step ${receivedStepClass}">
                        <span class="step-marker" aria-hidden="true">1</span>
                        <span class="step-label">RECEIVED</span>
                    </li>
                    <li class="status-step ${preparingStepClass}">
                        <span class="step-marker" aria-hidden="true">2</span>
                        <span class="step-label">PREPARING</span>
                    </li>
                    <li class="status-step ${readyStepClass}">
                        <span class="step-marker" aria-hidden="true">3</span>
                        <span class="step-label">READY</span>
                    </li>
                    <li class="status-step ${collectedStepClass}">
                        <span class="step-marker" aria-hidden="true">4</span>
                        <span class="step-label">COLLECTED</span>
                    </li>
                </ol>
            </c:when>
            <c:otherwise>
                <p class="message error">This order was cancelled and will not be prepared.</p>
            </c:otherwise>
        </c:choose>
    </section>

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
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/menu">Back to menu</a>
    </div>
</c:if>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
