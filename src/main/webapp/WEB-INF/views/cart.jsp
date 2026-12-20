<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ft" uri="http://foodtruck.example/functions" %>
<c:set var="pageTitle" value="Your Cart" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">Your order</p>
        <h1>Your Cart</h1>
    </div>
    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/menu">Continue shopping</a>
</div>

<c:if test="${not empty message}">
    <p class="message" role="status"><c:out value="${message}" /></p>
</c:if>

<c:choose>
    <c:when test="${empty cartView.lines}">
        <div class="empty-state">
            <p>Your cart is empty.</p>
            <p><a class="btn btn-primary" href="${pageContext.request.contextPath}/menu">Browse the menu</a></p>
        </div>
    </c:when>
    <c:otherwise>
        <div class="table-wrap" role="region" aria-label="Cart items" tabindex="0">
            <table class="cart-table">
                <thead>
                    <tr>
                        <th scope="col">Item</th>
                        <th scope="col">Unit price</th>
                        <th scope="col">Quantity</th>
                        <th scope="col">Actions</th>
                        <th scope="col">Line total</th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="line" items="${cartView.lines}">
                        <tr>
                            <td>
                                <div class="cart-item">
                                    <img class="cart-thumb" src="${pageContext.request.contextPath}${ft:imagePath(line.name, pageContext.servletContext)}" alt="${fn:escapeXml(line.name)}" width="800" height="600" loading="lazy">
                                    <span><c:out value="${line.name}" /></span>
                                </div>
                            </td>
                            <td>$<fmt:formatNumber value="${line.unitPrice}" minFractionDigits="2" maxFractionDigits="2" /></td>
                            <td>
                                <div class="inline-actions">
                                    <form method="post" action="${pageContext.request.contextPath}/cart">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="update">
                                        <input type="hidden" name="itemId" value="${line.itemId}">
                                        <div class="qty-field">
                                            <label for="cart-quantity-${line.itemId}">Qty</label>
                                            <input class="qty-input" type="number" id="cart-quantity-${line.itemId}" name="quantity" min="1" max="20" value="${line.quantity}">
                                        </div>
                                        <button type="submit" class="btn btn-secondary btn-small">Update</button>
                                    </form>
                                    <form method="post" action="${pageContext.request.contextPath}/cart">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="remove">
                                        <input type="hidden" name="itemId" value="${line.itemId}">
                                        <button type="submit" class="btn btn-danger btn-small">Remove</button>
                                    </form>
                                </div>
                            </td>
                            <td>$<fmt:formatNumber value="${line.lineTotal}" minFractionDigits="2" maxFractionDigits="2" /></td>
                        </tr>
                    </c:forEach>
                </tbody>
                <tfoot>
                    <tr>
                        <td colspan="4">Total</td>
                        <td>$<fmt:formatNumber value="${cartView.total}" minFractionDigits="2" maxFractionDigits="2" /></td>
                    </tr>
                </tfoot>
            </table>
        </div>

        <section class="checkout-panel" aria-labelledby="checkout-heading">
            <h2 id="checkout-heading">Pickup details</h2>
            <form method="post" action="${pageContext.request.contextPath}/orders" class="checkout-form">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <div class="form-field">
                    <label for="customerName">Name (optional)</label>
                    <input type="text" id="customerName" name="customerName" maxlength="100" autocomplete="name">
                </div>
                <button type="submit" class="btn btn-primary btn-large">Place Order</button>
            </form>
        </section>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
