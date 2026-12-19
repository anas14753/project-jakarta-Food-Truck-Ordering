<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta http-equiv="refresh" content="15">
    <title>Kitchen Dashboard</title>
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
            flex-wrap: wrap;
            padding: 1rem;
            background: var(--accent);
            color: #fff;
        }
        nav a { color: #fff; text-decoration: none; font-weight: 600; }
        nav .who { margin-left: auto; font-size: .9rem; }
        nav form { margin: 0; }
        main { max-width: 1080px; margin: 0 auto; padding: 2rem 1rem; }
        .message {
            padding: .75rem 1rem;
            background: #fff;
            border: 1px solid #f1e3d3;
            border-left: 4px solid var(--accent);
            border-radius: 8px;
        }
        table { width: 100%; border-collapse: collapse; background: #fff; }
        th, td { padding: .75rem; border-bottom: 1px solid #f1e3d3; text-align: left; vertical-align: top; }
        th { background: #fff3e6; }
        .order-items { margin: 0; padding-left: 1.1rem; }
        .order-actions { display: flex; gap: .5rem; flex-wrap: wrap; }
        .order-actions form { margin: 0; }
        .status { font-weight: 700; }
        .hint { color: var(--muted); font-size: .9rem; margin-top: 1rem; }
        button {
            padding: .4rem .7rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
        }
        button.secondary { background: #6c757d; }
    </style>
</head>
<body>
    <nav aria-label="Main navigation">
        <a href="${pageContext.request.contextPath}/menu">Menu</a>
        <a href="${pageContext.request.contextPath}/orders/status">Order Status</a>
        <span class="who">
            Signed in as <c:out value="${sessionScope.currentUsername}" />
            (<c:out value="${sessionScope.currentRole}" />)
        </span>
        <form method="post" action="${pageContext.request.contextPath}/logout">
            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
            <button type="submit" class="secondary">Log out</button>
        </form>
    </nav>

    <main>
        <h1>Kitchen Dashboard</h1>
        <c:if test="${not empty message}">
            <p class="message" role="status"><c:out value="${message}" /></p>
        </c:if>

        <c:choose>
            <c:when test="${empty orders}">
                <p>No active orders.</p>
            </c:when>
            <c:otherwise>
                <table>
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
                                            <li><c:out value="${item.itemName}" /> &times; <c:out value="${item.quantity}" /></li>
                                        </c:forEach>
                                    </ul>
                                </td>
                                <td>$<fmt:formatNumber value="${order.totalAmount}" minFractionDigits="2" maxFractionDigits="2" /></td>
                                <td class="status"><c:out value="${order.status}" /></td>
                                <td>
                                    <div class="order-actions">
                                        <c:forEach var="action" items="${order.actions}">
                                            <form method="post" action="${pageContext.request.contextPath}/kitchen">
                                                <input type="hidden" name="orderId" value="${order.id}">
                                                <input type="hidden" name="targetStatus" value="${action.target}">
                                                <input type="hidden" name="version" value="${order.version}">
                                                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                                <button type="submit"><c:out value="${action.label}" /></button>
                                            </form>
                                        </c:forEach>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
        <p class="hint">Oldest orders first. The queue refreshes automatically every 15 seconds.</p>
    </main>
</body>
</html>
