package com.foodtruck.web;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.service.OrderService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.eq;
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
    void doGetWithKnownNumberSetsPublicViewAndForwards() throws Exception {
        MenuItem fries = new MenuItem();
        fries.setId(4L);
        fries.setName("Fries");
        fries.setPrice(new BigDecimal("3.50"));
        Order order = new Order();
        order.setId(78L);
        order.setPickupNumber("P-0007");
        order.setCustomerName("Alice");
        order.setStatus(OrderStatus.READY);
        order.addItem(new OrderItem(fries, 1));
        when(request.getParameter("number")).thenReturn("P-0007");
        when(orderService.findByPickupNumber("P-0007")).thenReturn(order);
        when(request.getRequestDispatcher(OrderConfirmationServlet.VIEW)).thenReturn(dispatcher);

        servlet().doGet(request, response);

        ArgumentCaptor<Object> orderCaptor = ArgumentCaptor.forClass(Object.class);
        verify(request).setAttribute(eq("order"), orderCaptor.capture());
        PublicOrderView view = assertInstanceOf(PublicOrderView.class, orderCaptor.getValue());
        assertEquals("P-0007", view.getPickupNumber());
        assertEquals(OrderStatus.READY, view.getStatus());
        assertEquals(1, view.getItems().size());
        assertEquals("Fries", view.getItems().get(0).getItemName());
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
