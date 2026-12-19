package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.service.OrderService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderStatusServletTest {

    @Mock
    private OrderService orderService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private RequestDispatcher dispatcher;

    private OrderStatusServlet servlet() {
        OrderStatusServlet servlet = new OrderStatusServlet();
        servlet.setOrderService(orderService);
        return servlet;
    }

    @Test
    void doGetWithKnownNumberSetsOrderAndForwards() throws Exception {
        Order order = new Order();
        order.setPickupNumber("P-0001");
        when(request.getParameter("number")).thenReturn("  p-0001 ");
        when(orderService.findByPickupNumber("p-0001")).thenReturn(order);
        when(request.getRequestDispatcher(OrderStatusServlet.VIEW)).thenReturn(dispatcher);

        servlet().doGet(request, response);

        verify(request).setAttribute("order", order);
        verify(request).setAttribute("number", "p-0001");
        verify(request, never()).setAttribute(eq("error"), anyString());
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doGetWithUnknownNumberShowsCleanMessage() throws Exception {
        when(request.getParameter("number")).thenReturn("P-9999");
        when(orderService.findByPickupNumber("P-9999")).thenReturn(null);
        when(request.getRequestDispatcher(OrderStatusServlet.VIEW)).thenReturn(dispatcher);

        servlet().doGet(request, response);

        ArgumentCaptor<Object> errorCaptor = ArgumentCaptor.forClass(Object.class);
        verify(request).setAttribute(eq("error"), errorCaptor.capture());
        String error = String.valueOf(errorCaptor.getValue());
        assertTrue(error.contains("No order found") && error.contains("P-9999"));
        verify(request, never()).setAttribute(eq("order"), org.mockito.ArgumentMatchers.any());
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doGetWithoutNumberShowsLookupFormWithoutQuerying() throws Exception {
        when(request.getParameter("number")).thenReturn("   ");
        when(request.getRequestDispatcher(OrderStatusServlet.VIEW)).thenReturn(dispatcher);

        servlet().doGet(request, response);

        verifyNoInteractions(orderService);
        verify(dispatcher).forward(request, response);
    }
}
