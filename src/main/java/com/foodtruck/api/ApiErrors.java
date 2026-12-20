package com.foodtruck.api;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** Builds the uniform JSON error response used by all API exception mappers. */
final class ApiErrors {

    private ApiErrors() {
    }

    static Response response(int status, String message) {
        String safeMessage = message == null || message.isBlank() ? "Request failed." : message;
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErrorDto(safeMessage))
                .build();
    }
}
