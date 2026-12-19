<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:choose><c:when test="${empty categoryId}">New Category</c:when><c:otherwise>Edit Category</c:otherwise></c:choose></title>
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
        main { max-width: 520px; margin: 2rem auto; padding: 0 1rem; }
        .card {
            background: #fff;
            border: 1px solid #f1e3d3;
            border-radius: 10px;
            padding: 1.5rem;
        }
        label { display: block; margin-top: 1rem; font-weight: 600; }
        input[type="text"], input[type="number"] {
            width: 100%;
            padding: .5rem;
            border: 1px solid #d8cfc4;
            border-radius: 6px;
            font: inherit;
        }
        .error { color: #b42318; font-weight: 600; margin: .35rem 0 0; }
        .actions { display: flex; gap: .75rem; align-items: center; margin-top: 1.5rem; }
        button, .button-link {
            padding: .5rem .85rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
            text-decoration: none;
        }
        button.secondary { background: #6c757d; }
        .hint { color: var(--muted); font-size: .9rem; }
    </style>
</head>
<body>
    <nav aria-label="Main navigation">
        <a href="${pageContext.request.contextPath}/admin">Admin</a>
        <a href="${pageContext.request.contextPath}/menu">Menu</a>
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
        <div class="card">
            <h1>
                <c:choose>
                    <c:when test="${empty categoryId}">New Category</c:when>
                    <c:otherwise>Edit Category</c:otherwise>
                </c:choose>
            </h1>
            <form method="post" action="${formAction}">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <c:if test="${not empty categoryId}">
                    <input type="hidden" name="id" value="${categoryId}">
                </c:if>

                <label for="name">Name</label>
                <input type="text" id="name" name="name" maxlength="80" required
                       value="${fn:escapeXml(name)}">
                <c:if test="${not empty errors.name}">
                    <p class="error" role="alert"><c:out value="${errors.name}" /></p>
                </c:if>

                <label for="displayOrder">Display order</label>
                <input type="number" id="displayOrder" name="displayOrder" min="0" required
                       value="${fn:escapeXml(displayOrder)}">
                <c:if test="${not empty errors.displayOrder}">
                    <p class="error" role="alert"><c:out value="${errors.displayOrder}" /></p>
                </c:if>
                <p class="hint">Lower numbers appear first on the public menu.</p>

                <div class="actions">
                    <button type="submit">Save category</button>
                    <a class="button-link secondary" href="${pageContext.request.contextPath}/admin">Cancel</a>
                </div>
            </form>
        </div>
    </main>
</body>
</html>
