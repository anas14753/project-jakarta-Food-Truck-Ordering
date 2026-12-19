<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Order Status</title>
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
        .lookup {
            display: flex;
            gap: .6rem;
            align-items: center;
            flex-wrap: wrap;
            margin: 1rem 0 1.5rem;
        }
        .lookup input[type="text"] {
            padding: .45rem .6rem;
            border: 1px solid #d8cfc4;
            border-radius: 6px;
            min-width: 12rem;
        }
        button {
            padding: .45rem .85rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
        }
        .message {
            padding: .75rem 1rem;
            background: #fff;
            border: 1px solid #f1e3d3;
            border-left: 4px solid var(--accent);
            border-radius: 8px;
        }
        .message.error { border-left-color: #c92a2a; }
        .summary {
            padding: 1rem 1.25rem;
            background: #fff;
            border: 1px solid #f1e3d3;
            border-radius: 8px;
        }
        .summary p { margin: .35rem 0; }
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
        .links { margin-top: 1.5rem; }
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
        <h1>Order Status</h1>

        <form method="get" action="${pageContext.request.contextPath}/orders/status" class="lookup">
            <label for="number">Pickup number</label>
            <input type="text" id="number" name="number" maxlength="20"
                   value="<c:out value='${number}' />" placeholder="P-0001">
            <button type="submit">Check Status</button>
        </form>

        <c:if test="${not empty error}">
            <p class="message error" role="alert"><c:out value="${error}" /></p>
        </c:if>

        <c:if test="${not empty order}">
            <section class="summary">
                <p>Pickup number: <strong><c:out value="${order.pickupNumber}" /></strong></p>
                <c:if test="${not empty order.customerName}">
                    <p>Name: <c:out value="${order.customerName}" /></p>
                </c:if>
                <p>Current status: <span class="status"><c:out value="${order.status}" /></span></p>
            </section>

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

            <p class="links"><a href="${pageContext.request.contextPath}/menu">Back to menu</a></p>
        </c:if>
    </main>
</body>
</html>
