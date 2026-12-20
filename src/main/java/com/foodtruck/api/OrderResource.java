package com.foodtruck.api;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.service.Cart;
import com.foodtruck.service.CartService;
import com.foodtruck.service.NotFoundException;
import com.foodtruck.service.OrderService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Public ordering and status lookup, plus the kitchen status endpoint.
 *
 * <p>The resource only translates JSON to DTOs and delegates every business
 * rule to CartService and OrderService (the same services the web pages use).
 * The PATCH path is protected by AuthFilter as a KITCHEN-only endpoint.</p>
 */
@Path("/orders")
@Produces(MediaType.APPLICATION_JSON)
public class OrderResource {

    @Inject
    private CartService cartService;

    @Inject
    private OrderService orderService;

    @Context
    private UriInfo uriInfo;

    public OrderResource() {
    }

    OrderResource(CartService cartService, OrderService orderService) {
        this.cartService = cartService;
        this.orderService = orderService;
    }

    void setUriInfo(UriInfo uriInfo) {
        this.uriInfo = uriInfo;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response placeOrder(CreateOrderRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        Cart cart = new Cart();
        List<CreateOrderItemRequest> items = request.getItems();
        if (items != null) {
            for (CreateOrderItemRequest line : items) {
                if (line == null) {
                    throw new IllegalArgumentException("Each order item is required.");
                }
                if (line.getQuantity() == null) {
                    throw new IllegalArgumentException("Quantity is required.");
                }
                cartService.addItem(cart, line.getItemId(), line.getQuantity());
            }
        }
        Order order = orderService.placeOrder(cart, request.getCustomerName());
        URI location = locationFor(order.getPickupNumber());
        return Response.created(location)
                .entity(OrderDto.from(order))
                .build();
    }

    @GET
    @Path("/{number}")
    public PublicOrderDto getOrder(@PathParam("number") String pickupNumber) {
        Order order = orderService.findByPickupNumber(pickupNumber);
        if (order == null) {
            throw new NotFoundException("Order " + pickupNumber + " was not found.");
        }
        return PublicOrderDto.from(order);
    }

    @PATCH
    @Path("/{id}/status")
    @Consumes(MediaType.APPLICATION_JSON)
    public OrderDto updateStatus(@PathParam("id") String rawOrderId, StatusUpdateRequest request) {
        Long orderId = parseOrderId(rawOrderId);
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        OrderStatus target = parseStatus(request.getStatus());
        if (request.getVersion() == null) {
            throw new IllegalArgumentException("Version is required.");
        }
        Order changed = orderService.changeStatus(orderId, target, request.getVersion());
        return OrderDto.from(changed);
    }

    private URI locationFor(String pickupNumber) {
        if (uriInfo == null) {
            return URI.create("/api/orders/" + pickupNumber);
        }
        return uriInfo.getBaseUriBuilder()
                .path("orders")
                .path(pickupNumber)
                .build();
    }

    private static Long parseOrderId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Order id is required.");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Order id must be a whole number.");
        }
    }

    private static OrderStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Status is required.");
        }
        try {
            return OrderStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unknown status. Use RECEIVED, PREPARING, READY, COLLECTED or CANCELLED.");
        }
    }
}
