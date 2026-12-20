package com.foodtruck.api;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * Activates JAX-RS under {@code /api}. All REST resources and exception
 * mappers are discovered automatically.
 */
@ApplicationPath("/api")
public class FoodTruckApplication extends Application {
}
