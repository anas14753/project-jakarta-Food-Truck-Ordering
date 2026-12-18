<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${appName}" /></title>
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
        header {
            background: var(--accent);
            color: #fff;
            padding: 2rem 1rem;
            text-align: center;
        }
        header h1 { margin: 0; font-size: 2rem; }
        header p { margin: .5rem 0 0; opacity: .9; }
        main { max-width: 720px; margin: 0 auto; padding: 2rem 1rem; }
        nav ul {
            list-style: none;
            padding: 0;
            margin: 0;
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
            gap: .75rem;
        }
        nav a {
            display: block;
            padding: .9rem 1rem;
            text-align: center;
            text-decoration: none;
            color: var(--ink);
            background: #fff;
            border: 1px solid #f1e3d3;
            border-radius: 10px;
            font-weight: 600;
            transition: transform .1s ease, box-shadow .1s ease;
        }
        nav a:hover { transform: translateY(-2px); box-shadow: 0 4px 12px rgba(0,0,0,.08); }
        footer { text-align: center; color: var(--muted); font-size: .875rem; padding: 2rem 1rem; }
    </style>
</head>
<body>
    <header>
        <h1><c:out value="${appName}" /></h1>
        <p>Order ahead. Pick up when it&rsquo;s ready.</p>
    </header>

    <main>
        <nav aria-label="Main navigation">
            <ul>
                <li><a href="${pageContext.request.contextPath}/menu">View Menu</a></li>
                <li><a href="${pageContext.request.contextPath}/cart">My Cart</a></li>
                <li><a href="${pageContext.request.contextPath}/orders/status">Order Status</a></li>
                <li><a href="${pageContext.request.contextPath}/kitchen">Kitchen</a></li>
                <li><a href="${pageContext.request.contextPath}/login">Login</a></li>
            </ul>
        </nav>
    </main>

    <footer>
        <p>Jakarta EE Food Truck Ordering</p>
    </footer>
</body>
</html>
