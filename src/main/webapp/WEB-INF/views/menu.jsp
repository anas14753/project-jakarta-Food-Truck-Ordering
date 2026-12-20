<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ft" uri="http://foodtruck.example/functions" %>
<c:set var="pageTitle" value="Menu" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">Fresh today</p>
        <h1>Our Menu</h1>
        <p class="lead">Pick your favourites from today&rsquo;s categories. Only available items can be added to your cart.</p>
    </div>
    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/cart">View cart</a>
</div>

<c:forEach var="category" items="${categories}">
    <section class="menu-section">
        <div class="section-heading">
            <h2><c:out value="${category.name}" /></h2>
        </div>
        <div class="item-grid">
            <c:forEach var="item" items="${category.items}">
                <article class="item-card">
                    <div class="item-media">
                        <img class="item-image${item.available ? '' : ' is-unavailable'}" src="${pageContext.request.contextPath}${ft:imagePath(item.name, pageContext.servletContext)}" alt="${fn:escapeXml(item.name)}" width="800" height="600" loading="lazy">
                    </div>
                    <div class="item-card-head">
                        <h3><c:out value="${item.name}" /></h3>
                        <c:choose>
                            <c:when test="${item.available}">
                                <span class="badge badge-on">Available</span>
                            </c:when>
                            <c:otherwise>
                                <span class="badge badge-off">Unavailable</span>
                            </c:otherwise>
                        </c:choose>
                    </div>
                    <p class="item-description"><c:out value="${item.description}" /></p>
                    <div class="item-card-footer">
                        <p class="price"><span class="currency">$</span><fmt:formatNumber value="${item.price}" minFractionDigits="2" maxFractionDigits="2" /></p>
                        <c:if test="${item.available}">
                            <form method="post" action="${pageContext.request.contextPath}/cart" class="add-form">
                                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                <input type="hidden" name="action" value="add">
                                <input type="hidden" name="itemId" value="${item.id}">
                                <div class="qty-field">
                                    <label for="menu-quantity-${item.id}">Quantity</label>
                                    <input class="qty-input" type="number" id="menu-quantity-${item.id}" name="quantity" min="1" max="20" value="1">
                                </div>
                                <button type="submit" class="btn btn-primary">Add to Cart</button>
                            </form>
                        </c:if>
                    </div>
                </article>
            </c:forEach>
        </div>
    </section>
</c:forEach>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
