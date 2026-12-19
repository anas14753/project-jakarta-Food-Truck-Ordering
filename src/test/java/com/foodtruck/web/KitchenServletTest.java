package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.service.ConflictException;
import com.foodtruck.service.OrderService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KitchenServletTest {

    @Mock
    private OrderService orderService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private RequestDispatcher dispatcher;

    private KitchenServlet servlet;

    @BeforeEach
    void setUp() {
        servlet = new KitchenServlet();
        servlet.setOrderService(orderService);
    }

    private static Order order(long id, String pickupNumber, OrderStatus status, long version) {
        Order order = new Order();
        order.setId(id);
        order.setPickupNumber(pickupNumber);
        order.setStatus(status);
        order.setVersion(version);
        order.setTotalAmount(BigDecimal.TEN);
        return order;
    }

    @SuppressWarnings("unchecked")
    @Test
    void doGetLoadsQueueBuildsViewsAndConsumesFlashMessage() throws Exception {
        Order order = order(1L, "P-0001", OrderStatus.RECEIVED, 0L);
        when(orderService.findKitchenQueue()).thenReturn(List.of(order));
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(KitchenServlet.FLASH_ATTRIBUTE)).thenReturn("Saved");
        when(request.getRequestDispatcher(KitchenServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        ArgumentCaptor<List<KitchenOrderView>> captor = ArgumentCaptor.forClass(List.class);
        verify(request).setAttribute(eq(KitchenServlet.QUEUE_ATTRIBUTE), captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("P-0001", captor.getValue().get(0).getPickupNumber());
        assertEquals(List.of(OrderStatus.PREPARING, OrderStatus.CANCELLED),
                captor.getValue().get(0).getActions().stream().map(KitchenAction::getTarget).toList());
        verify(request).setAttribute("message", "Saved");
        verify(session).removeAttribute(KitchenServlet.FLASH_ATTRIBUTE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doPostCallsChangeStatusAndRedirectsWithSuccessMessage() throws Exception {
        when(request.getParameter("orderId")).thenReturn("5");
        when(request.getParameter("targetStatus")).thenReturn("PREPARING");
        when(request.getParameter("version")).thenReturn("2");
        when(orderService.changeStatus(5L, OrderStatus.PREPARING, 2L))
                .thenReturn(order(5L, "P-0005", OrderStatus.PREPARING, 3L));
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(orderService).changeStatus(5L, OrderStatus.PREPARING, 2L);
        verify(session).setAttribute(KitchenServlet.FLASH_ATTRIBUTE,
                "Order P-0005 is now PREPARING.");
        verify(response).sendRedirect("/foodtruck/kitchen");
    }

    @Test
    void doPostShowsConflictMessageFromStaleOrIllegalTransition() throws Exception {
        when(request.getParameter("orderId")).thenReturn("5");
        when(request.getParameter("targetStatus")).thenReturn("READY");
        when(request.getParameter("version")).thenReturn("1");
        when(orderService.changeStatus(5L, OrderStatus.READY, 1L))
                .thenThrow(new ConflictException(
                        "Order P-0005 was already updated by someone else. Reload it and try again."));
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(session).setAttribute(KitchenServlet.FLASH_ATTRIBUTE,
                "Order P-0005 was already updated by someone else. Reload it and try again.");
        verify(response).sendRedirect("/foodtruck/kitchen");
    }

    @Test
    void doPostRejectsMalformedStatusWithoutCallingService() throws Exception {
        when(request.getParameter("orderId")).thenReturn("5");
        when(request.getParameter("version")).thenReturn("2");
        when(request.getParameter("targetStatus")).thenReturn("BOGUS");
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verifyNoInteractions(orderService);
        verify(session).setAttribute(KitchenServlet.FLASH_ATTRIBUTE, "Unknown target status.");
        verify(response).sendRedirect("/foodtruck/kitchen");
    }

    @Test
    void doPostRejectsMissingOrderIdWithoutCallingService() throws Exception {
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verifyNoInteractions(orderService);
        verify(session).setAttribute(KitchenServlet.FLASH_ATTRIBUTE, "Order id is missing.");
        verify(response).sendRedirect("/foodtruck/kitchen");
    }
}
