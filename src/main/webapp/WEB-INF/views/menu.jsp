<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Menu</title>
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
        section { margin-bottom: 2rem; }
        h2 { border-bottom: 2px solid #f1e3d3; padding-bottom: .25rem; }
        .items {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
            gap: 1rem;
        }
        .item {
            background: #fff;
            border: 1px solid #f1e3d3;
            border-radius: 10px;
            padding: 1rem;
            display: flex;
            flex-direction: column;
            gap: .5rem;
        }
        .item h3 { margin: 0; font-size: 1.1rem; }
        .item p { margin: 0; color: var(--muted); }
        .price { font-weight: 700; }
        form { display: flex; gap: .5rem; align-items: center; margin-top: auto; }
        input[type="number"] { width: 4.5rem; padding: .35rem; }
        button {
            padding: .45rem .8rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
        }
        .badge-unavailable {
            align-self: flex-start;
            padding: .25rem .6rem;
            background: #e9ecef;
            color: var(--muted);
            border-radius: 999px;
            font-size: .85rem;
            font-weight: 600;
        }
    </style>
</head>
<body>
    <nav aria-label="Main navigation">
        <a href="${pageContext.request.contextPath}/home">Home</a>
        <a href="${pageContext.request.contextPath}/cart">Cart</a>
        <a href="${pageContext.request.contextPath}/orders/status">Order Status</a>
    </nav>

    <main>
        <h1>Our Menu</h1>

        <c:forEach var="category" items="${categories}">
            <section>
                <h2><c:out value="${category.name}" /></h2>
                <div class="items">
                    <c:forEach var="item" items="${category.items}">
                        <article class="item">
                            <h3><c:out value="${item.name}" /></h3>
                            <p><c:out value="${item.description}" /></p>
                            <p class="price">$<fmt:formatNumber value="${item.price}" minFractionDigits="2" maxFractionDigits="2" /></p>
                            <c:choose>
                                <c:when test="${item.available}">
                                    <form method="post" action="${pageContext.request.contextPath}/cart">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="action" value="add">
                                        <input type="hidden" name="itemId" value="${item.id}">
                                        <input type="number" name="quantity" min="1" max="20" value="1" aria-label="Quantity">
                                        <button type="submit">Add to Cart</button>
                                    </form>
                                </c:when>
                                <c:otherwise>
                                    <span class="badge-unavailable">Unavailable</span>
                                </c:otherwise>
                            </c:choose>
                        </article>
                    </c:forEach>
                </div>
            </section>
        </c:forEach>
    </main>
</body>
</html>
