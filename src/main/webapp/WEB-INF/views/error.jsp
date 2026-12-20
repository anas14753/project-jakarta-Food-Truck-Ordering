<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${errorStatus}" /> - <c:out value="${errorMessage}" /></title>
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
        main {
            max-width: 720px;
            margin: 0 auto;
            padding: 2rem 1rem;
        }
        .card {
            background: #fff;
            border: 1px solid #e9d8c8;
            border-radius: 8px;
            padding: 1.5rem;
        }
        .card code { color: var(--muted); }
        a { color: var(--accent); }
        nav { margin-top: 1.5rem; display: flex; gap: 1.25rem; flex-wrap: wrap; }
    </style>
</head>
<body>
<header>
    <h1><c:out value="${errorStatus}" /> - <c:out value="${errorMessage}" /></h1>
</header>
<main>
    <div class="card">
        <p>The request could not be completed.</p>
        <p>You can go back to the <a href="${pageContext.request.contextPath}/">home page</a>
            or open the <a href="${pageContext.request.contextPath}/menu">menu</a>.</p>
    </div>
    <nav>
        <a href="${pageContext.request.contextPath}/">Home</a>
        <a href="${pageContext.request.contextPath}/menu">Menu</a>
    </nav>
</main>
</body>
</html>
