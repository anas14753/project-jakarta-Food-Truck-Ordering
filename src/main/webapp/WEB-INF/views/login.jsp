<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Staff Login</title>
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
        main { max-width: 420px; margin: 3rem auto; padding: 0 1rem; }
        .card {
            background: #fff;
            border: 1px solid #f1e3d3;
            border-radius: 10px;
            padding: 1.5rem;
        }
        label { display: block; margin-top: .9rem; font-weight: 600; }
        input[type="text"], input[type="password"] {
            width: 100%;
            padding: .5rem;
            border: 1px solid #d8cfc4;
            border-radius: 6px;
            font: inherit;
        }
        button {
            margin-top: 1.25rem;
            padding: .55rem 1rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
        }
        .error { color: #b42318; font-weight: 600; }
        .message { color: #146c43; font-weight: 600; }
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
        <div class="card">
            <h1>Staff Login</h1>
            <c:if test="${not empty message}">
                <p class="message" role="status"><c:out value="${message}" /></p>
            </c:if>
            <c:if test="${not empty error}">
                <p class="error" role="alert"><c:out value="${error}" /></p>
            </c:if>
            <form method="post" action="${pageContext.request.contextPath}/login">
                <input type="hidden" name="csrfToken" value="${csrfToken}">
                <label for="username">Username</label>
                <input type="text" id="username" name="username" required maxlength="50"
                       autocomplete="username" value="${fn:escapeXml(username)}">
                <label for="password">Password</label>
                <input type="password" id="password" name="password" required
                       autocomplete="current-password">
                <button type="submit">Log in</button>
            </form>
        </div>
    </main>
</body>
</html>
