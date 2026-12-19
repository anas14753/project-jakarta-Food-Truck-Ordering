<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Admin - Menu Management</title>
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
        main { max-width: 1100px; margin: 0 auto; padding: 2rem 1rem; }
        .message {
            padding: .75rem 1rem;
            background: #fff;
            border: 1px solid #f1e3d3;
            border-left: 4px solid var(--accent);
            border-radius: 8px;
        }
        .section-head { display: flex; align-items: center; justify-content: space-between; gap: 1rem; }
        table { width: 100%; border-collapse: collapse; background: #fff; margin-bottom: 2rem; }
        th, td { padding: .7rem; border-bottom: 1px solid #f1e3d3; text-align: left; vertical-align: top; }
        th { background: #fff3e6; }
        .row-actions { display: flex; gap: .5rem; flex-wrap: wrap; align-items: center; }
        .row-actions form { margin: 0; }
        .badge { padding: .2rem .55rem; border-radius: 999px; font-size: .85rem; font-weight: 600; }
        .badge-on { background: #d1f2df; color: #146c43; }
        .badge-off { background: #e9ecef; color: var(--muted); }
        .hint { color: var(--muted); font-size: .9rem; }
        button, .button-link {
            padding: .4rem .7rem;
            background: var(--accent);
            color: #fff;
            border: none;
            border-radius: 6px;
            font-weight: 600;
            cursor: pointer;
            text-decoration: none;
            font-size: .9rem;
        }
        button.secondary { background: #6c757d; }
        button.danger { background: #b42318; }
        a { color: var(--accent); }
    </style>
</head>
<body>
    <nav aria-label="Main navigation">
        <a href="${pageContext.request.contextPath}/menu">Menu</a>
        <a href="${pageContext.request.contextPath}/kitchen">Kitchen</a>
        <a href="${pageContext.request.contextPath}/admin">Admin</a>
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
        <h1>Menu Management</h1>
        <c:if test="${not empty message}">
            <p class="message" role="status"><c:out value="${message}" /></p>
        </c:if>

        <section>
            <div class="section-head">
                <h2>Categories</h2>
                <a class="button-link" href="${pageContext.request.contextPath}/admin/categories/new">New category</a>
            </div>
            <table>
                <thead>
                    <tr>
                        <th scope="col">Name</th>
                        <th scope="col">Display order</th>
                        <th scope="col">Actions</th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="category" items="${categories}">
                        <tr>
                            <td><c:out value="${category.name}" /></td>
                            <td><c:out value="${category.displayOrder}" /></td>
                            <td>
                                <a href="${pageContext.request.contextPath}/admin/categories/edit?id=${category.id}">Edit</a>
                            </td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </section>

        <section>
            <div class="section-head">
                <h2>Menu items</h2>
                <a class="button-link" href="${pageContext.request.contextPath}/admin/items/new">New item</a>
            </div>
            <table>
                <thead>
                    <tr>
                        <th scope="col">Category</th>
                        <th scope="col">Name</th>
                        <th scope="col">Price</th>
                        <th scope="col">Availability</th>
                        <th scope="col">Actions</th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="item" items="${items}">
                        <tr>
                            <td><c:out value="${item.category.name}" /></td>
                            <td>
                                <strong><c:out value="${item.name}" /></strong>
                                <c:if test="${not empty item.description}">
                                    <div class="hint"><c:out value="${item.description}" /></div>
                                </c:if>
                            </td>
                            <td>$<fmt:formatNumber value="${item.price}" minFractionDigits="2" maxFractionDigits="2" /></td>
                            <td>
                                <c:choose>
                                    <c:when test="${item.available}">
                                        <span class="badge badge-on">Available</span>
                                    </c:when>
                                    <c:otherwise>
                                        <span class="badge badge-off">Unavailable</span>
                                    </c:otherwise>
                                </c:choose>
                            </td>
                            <td>
                                <div class="row-actions">
                                    <a href="${pageContext.request.contextPath}/admin/items/edit?id=${item.id}">Edit</a>
                                    <form method="post" action="${pageContext.request.contextPath}/admin/items/availability">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="itemId" value="${item.id}">
                                        <input type="hidden" name="available" value="${item.available ? 'false' : 'true'}">
                                        <button type="submit"><c:out value="${item.available ? 'Disable' : 'Enable'}" /></button>
                                    </form>
                                    <form method="post" action="${pageContext.request.contextPath}/admin/items/delete">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                        <input type="hidden" name="itemId" value="${item.id}">
                                        <button type="submit" class="danger">Delete</button>
                                    </form>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </section>
        <p class="hint">
            Items used by past orders are never deleted: they are disabled instead.
            Editing an item's name or price does not change orders that were already placed.
        </p>
    </main>
</body>
</html>
