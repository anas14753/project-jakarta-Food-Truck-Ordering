package com.foodtruck.api;

import com.foodtruck.service.OrderService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/**
 * Active kitchen queue, oldest first. AuthFilter restricts /api/kitchen/* to
 * the KITCHEN role. Reuses the same OrderService as the kitchen page.
 */
@Path("/kitchen")
@Produces(MediaType.APPLICATION_JSON)
public class KitchenResource {

    @Inject
    private OrderService orderService;

    public KitchenResource() {
    }

    KitchenResource(OrderService orderService) {
        this.orderService = orderService;
    }

    @GET
    @Path("/queue")
    public List<OrderDto> getQueue() {
        return orderService.findKitchenQueue().stream()
                .map(OrderDto::from)
                .toList();
    }
}
