<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Order Confirmed</title>
    <style>
        :root { --accent: #d9480f; --ink: #212529; --muted: #6c757d; --bg: #fff8f0; }
        * { box-sizing: border-box; }
        body {
            margin: 0;
            font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
            color: var(--ink);
            background: var(--bg);
            line-height: 1.5;
        }
        nav {
            display: flex;
            gap: 1rem;
            align-items: center;
            padding: 1rem;
            background: var(--accent);
        }
        nav a { color: #fff; text-decoration: none; font-weight: 600; }
        main { max-width: 960px; margin: 0 auto; padding: 2rem 1rem; }
        .pickup {
            padding: 1rem 1.25rem;
            background: #fff;
            border: 1px solid #f1e3d3;
            border-left: 4px solid var(--accent);
            border-radius: 8px;
            font-size: 1.15rem;
        }
        .pickup strong { font-size: 1.6rem; letter-spacing: .05em; }
        .status {
            display: inline-block;
            padding: .2rem .65rem;
            background: #fff3e6;
            border: 1px solid #f1c9a5;
            border-radius: 999px;
            font-weight: 700;
        }
        table { width: 100%; border-collapse: collapse; background: #fff; margin-top: 1.25rem; }
        th, td { padding: .75rem; border-bottom: 1px solid #f1e3d3; text-align: left; }
        tfoot td { font-weight: 700; border-bottom: none; }
        .links { display: flex; gap: 1rem; flex-wrap: wrap; margin-top: 1.5rem; }
        a { color: var(--accent); }
    </style>
</head>
<body>
    <nav aria-label="Main navigation">
        <a href="${pageContext.request.contextPath}/home">Home</a>
        <a href="${pageContext.request.contextPath}/menu">Menu</a>
        <a href="${pageContext.request.contextPath}/cart">Cart</a>
        <a href="${pageContext.request.contextPath}/orders/status">Order Status</a>
    </nav>

    <main>
        <h1>Order Confirmed</h1>
        <p class="pickup">
            Your pickup number is <strong><c:out value="${order.pickupNumber}" /></strong>
        </p>

        <p>Current status: <span class="status"><c:out value="${order.status}" /></span></p>
        <c:if test="${not empty order.customerName}">
            <p>Name: <c:out value="${order.customerName}" /></p>
        </c:if>

        <table>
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
            <tfoot>
                <tr>
                    <td colspan="3">Total</td>
                    <td>$<fmt:formatNumber value="${order.totalAmount}" minFractionDigits="2" maxFractionDigits="2" /></td>
                </tr>
            </tfoot>
        </table>

        <p class="links">
            <c:url var="statusUrl" value="/orders/status">
                <c:param name="number" value="${order.pickupNumber}" />
            </c:url>
            <a href="${statusUrl}">Check your order status</a>
            <a href="${pageContext.request.contextPath}/menu">Back to menu</a>
        </p>
    </main>
</body>
</html>
