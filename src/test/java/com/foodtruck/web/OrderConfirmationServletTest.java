package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.service.OrderService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderConfirmationServletTest {

    @Mock
    private OrderService orderService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private RequestDispatcher dispatcher;

    private OrderConfirmationServlet servlet() {
        OrderConfirmationServlet servlet = new OrderConfirmationServlet();
        servlet.setOrderService(orderService);
        return servlet;
    }

    @Test
    void doGetWithKnownNumberSetsOrderAndForwards() throws Exception {
        Order order = new Order();
        order.setPickupNumber("P-0007");
        when(request.getParameter("number")).thenReturn("P-0007");
        when(orderService.findByPickupNumber("P-0007")).thenReturn(order);
        when(request.getRequestDispatcher(OrderConfirmationServlet.VIEW)).thenReturn(dispatcher);

        servlet().doGet(request, response);

        verify(request).setAttribute("order", order);
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doGetWithoutNumberRedirectsToStatusPage() throws Exception {
        when(request.getParameter("number")).thenReturn("  ");
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet().doGet(request, response);

        verifyNoInteractions(orderService);
        verify(response).sendRedirect("/foodtruck/orders/status");
        verify(request, never()).getRequestDispatcher(OrderConfirmationServlet.VIEW);
    }

    @Test
    void doGetWithUnknownNumberRedirectsToStatusPageWithNumber() throws Exception {
        when(request.getParameter("number")).thenReturn("P-9999");
        when(orderService.findByPickupNumber("P-9999")).thenReturn(null);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet().doGet(request, response);

        verify(response).sendRedirect("/foodtruck/orders/status?number=P-9999");
        verify(request, never()).getRequestDispatcher(OrderConfirmationServlet.VIEW);
    }
}
