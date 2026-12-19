<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:choose><c:when test="${empty itemId}">New Menu Item</c:when><c:otherwise>Edit Menu Item</c:otherwise></c:choose></title>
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
        main { max-width: 560px; margin: 2rem auto; padding: 0 1rem; }
        .card {
            background: #fff;
            border: 1px solid #f1e3d3;
            border-radius: 10px;
            padding: 1.5rem;
        }
        label { display: block; margin-top: 1rem; font-weight: 600; }
        input[type="text"], input[type="number"], select, textarea {
            width: 100%;
            padding: .5rem;
            border: 1px solid #d8cfc4;
            border-radius: 6px;
            font: inherit;
        }
        textarea { min-height: 5rem; resize: vertical; }
        .checkbox-row { display: flex; gap: .5rem; align-items: center; margin-top: 1rem; }
        .checkbox-row input { width: auto; }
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
                    <c:when test="${empty itemId}">New Menu Item</c:when>
                    <c:otherwise>Edit Menu Item</c:otherwise>
                </c:choose>
            </h1>
            <form method="post" action="${formAction}">
                <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                <c:if test="${not empty itemId}">
                    <input type="hidden" name="id" value="${itemId}">
                </c:if>

                <label for="categoryId">Category</label>
                <select id="categoryId" name="categoryId" required>
                    <option value="">Choose a category</option>
                    <c:forEach var="category" items="${categories}">
                        <option value="${category.id}" ${category.id == categoryId ? 'selected' : ''}>
                            <c:out value="${category.name}" />
                        </option>
                    </c:forEach>
                </select>
                <c:if test="${not empty errors.categoryId}">
                    <p class="error" role="alert"><c:out value="${errors.categoryId}" /></p>
                </c:if>

                <label for="name">Name</label>
                <input type="text" id="name" name="name" maxlength="100" required
                       value="${fn:escapeXml(name)}">
                <c:if test="${not empty errors.name}">
                    <p class="error" role="alert"><c:out value="${errors.name}" /></p>
                </c:if>

                <label for="description">Description</label>
                <textarea id="description" name="description" maxlength="255"><c:out value="${description}" /></textarea>
                <c:if test="${not empty errors.description}">
                    <p class="error" role="alert"><c:out value="${errors.description}" /></p>
                </c:if>

                <label for="price">Price</label>
                <input type="text" id="price" name="price" inputmode="decimal" required
                       placeholder="8.50" value="${fn:escapeXml(price)}">
                <c:if test="${not empty errors.price}">
                    <p class="error" role="alert"><c:out value="${errors.price}" /></p>
                </c:if>
                <p class="hint">Use at least 0.01 and at most 2 decimal places.</p>

                <div class="checkbox-row">
                    <input type="checkbox" id="available" name="available" value="true"
                           ${available ? 'checked' : ''}>
                    <label for="available" style="margin: 0;">Available on the public menu</label>
                </div>

                <div class="actions">
                    <button type="submit">Save item</button>
                    <a class="button-link secondary" href="${pageContext.request.contextPath}/admin">Cancel</a>
                </div>
            </form>
        </div>
    </main>
</body>
</html>
