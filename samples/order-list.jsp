<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%-- Order list: shown to signed-in staff only --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <%@ include file="/WEB-INF/views/common/meta.jsp" %>
    <title>Orders</title>
    <style>
        /* Layout */
        .order-table { width: 100%; border-collapse: collapse; margin: 24px 0; }
        .order-table th, .order-table td { padding: 12px 16px; border-bottom: 1px solid #e5e7eb; }
        .order-row:hover { background: rgba(53, 116, 240, .06); }
        .badge[data-status="PAID"] { color: #15803d; font-weight: 600 !important; }
        @media (max-width: 768px) {
            .order-table { font-size: 0.875rem; }
        }
    </style>
</head>
<body>
<% String keyword = request.getParameter("q"); %>
<h1>Orders for ${sessionScope.store.name}</h1>
<p style="color: #6b7280; margin-bottom: 8px">Search: <%= keyword %></p>

<table class="order-table">
    <c:forEach var="order" items="${orders}" varStatus="status">
        <tr class="order-row" onclick="openOrder(${order.id}); return false;">
            <td>${status.index + 1}</td>
            <td><fmt:formatDate value="${order.createdAt}" pattern="yyyy-MM-dd HH:mm"/></td>
            <td><span class="badge" data-status="${order.status}">${order.status}</span></td>
            <td><fmt:formatNumber value="${order.amount}" type="currency"/></td>
        </tr>
    </c:forEach>
    <c:if test="${empty orders}">
        <tr><td colspan="4">No orders yet.</td></tr>
    </c:if>
</table>

<script src="/static/js/common.js?v=${applicationScope.assetVersion}"></script>
<script>
    const contextPath = '<%= request.getContextPath() %>';
    const PHONE = /^01[016789]-?\d{3,4}-?\d{4}$/;

    function openOrder(id) {
        location.href = contextPath + '/orders/' + id;
    }

    class OrderFilter {
        constructor(form) { this.form = form; }
        apply = async (status) => {
            const res = await fetch(contextPath + '/api/orders?status=' + status);
            const { items, total } = await res.json();
            console.log(`loaded \${items.length} of \${total}`);
        };
    }

    document.querySelectorAll('.order-row').forEach((row, i) => {
        row.dataset.index = String(i);
    });
</script>
</body>
</html>
