package com.foodtruck.api;

import com.foodtruck.service.MenuService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/** Read-only public menu for customers. Reuses the same MenuService as /menu. */
@Path("/menu")
@Produces(MediaType.APPLICATION_JSON)
public class MenuResource {

    @Inject
    private MenuService menuService;

    public MenuResource() {
    }

    MenuResource(MenuService menuService) {
        this.menuService = menuService;
    }

    @GET
    public List<CategoryDto> getMenu() {
        return menuService.getMenuByCategory().stream()
                .map(CategoryDto::from)
                .toList();
    }
}
