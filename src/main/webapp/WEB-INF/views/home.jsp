<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Home" />
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="hero">
    <p class="eyebrow">Order ahead &middot; Pick up fresh</p>
    <h1><c:out value="${appName}" /></h1>
    <p class="lead">Browse today&rsquo;s menu, build your cart and order ahead. We&rsquo;ll have your pickup number ready when your food is.</p>
    <div class="hero-actions">
        <a class="btn btn-primary" href="${pageContext.request.contextPath}/menu">View Menu</a>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/cart">My Cart</a>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/orders/status">Order Status</a>
    </div>
</section>

<section class="feature-grid" aria-label="How ordering works">
    <article class="feature-card">
        <p class="eyebrow">1. Choose</p>
        <h3>Browse the menu</h3>
        <p>See today&rsquo;s categories, prices and availability at a glance.</p>
    </article>
    <article class="feature-card">
        <p class="eyebrow">2. Order</p>
        <h3>Build your cart</h3>
        <p>Set quantities, review your total and place your order ahead of time.</p>
    </article>
    <article class="feature-card">
        <p class="eyebrow">3. Collect</p>
        <h3>Track your pickup</h3>
        <p>Use your pickup number to follow the order from kitchen to counter.</p>
    </article>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
