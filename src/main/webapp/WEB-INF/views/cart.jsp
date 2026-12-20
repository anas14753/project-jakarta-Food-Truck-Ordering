<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Your Cart</title>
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
        .message {
            padding: .75rem 1rem;
            background: #fff;
            border: 1px solid #f1e3d3;
            border-left: 4px solid var(--accent);
            border-radius: 8px;
        }
        table { width: 100%; border-collapse: collapse; background: #fff; }
        th, td { padding: .75rem; border-bottom: 1px solid #f1e3d3; text-align: left; }
        tfoot td { font-weight: 700; border-bottom: none; }
        .actions { display: flex; gap: .5rem; align-items: center; flex-wrap: wrap; }
        form { display: inline-flex; gap: .4rem; align-items: center; margin: 0; }
        input[type="number"] { width: 4.5rem; padding: .35rem; }
        .checkout {
            display: flex;
            gap: .75rem;
            align-items: center;
            flex-wrap: wrap;
            margin-top: 1.25rem;
        }
        .checkout input[type="text"] {
            padding: .4rem .55rem;
            border: 1px solid #d8cfc4;
            border-radius: 6px;
            min-width: 14rem;
        }
        button {
            padding: .4rem .75rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
        }
        button.secondary { background: #6c757d; }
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
        <c:choose>
            <c:when test="${empty cartView.lines}">
                <h1>Your Cart</h1>
                <c:if test="${not empty message}">
                    <p class="message" role="status"><c:out value="${message}" /></p>
                </c:if>
                <p>Your cart is empty.</p>
                <p><a href="${pageContext.request.contextPath}/menu">Browse the menu</a></p>
            </c:when>
            <c:otherwise>
                <h1>Your Cart</h1>
                <c:if test="${not empty message}">
                    <p class="message" role="status"><c:out value="${message}" /></p>
                </c:if>
                <table>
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
                                <td><c:out value="${line.name}" /></td>
                                <td>$<fmt:formatNumber value="${line.unitPrice}" minFractionDigits="2" maxFractionDigits="2" /></td>
                                <td>
                                    <div class="actions">
                                        <form method="post" action="${pageContext.request.contextPath}/cart">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="action" value="update">
                                            <input type="hidden" name="itemId" value="${line.itemId}">
                                            <input type="number" name="quantity" min="1" max="20" value="${line.quantity}" aria-label="Quantity">
                                            <button type="submit">Update</button>
                                        </form>
                                        <form method="post" action="${pageContext.request.contextPath}/cart">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                            <input type="hidden" name="action" value="remove">
                                            <input type="hidden" name="itemId" value="${line.itemId}">
                                            <button type="submit" class="secondary">Remove</button>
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
                <form method="post" action="${pageContext.request.contextPath}/orders" class="checkout">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                    <label for="customerName">Name (optional)</label>
                    <input type="text" id="customerName" name="customerName" maxlength="100" autocomplete="name">
                    <button type="submit">Place Order</button>
                </form>
            </c:otherwise>
        </c:choose>
    </main>
</body>
</html>
