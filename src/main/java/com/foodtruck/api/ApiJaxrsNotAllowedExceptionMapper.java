package com.foodtruck.api;

import jakarta.ws.rs.NotAllowedException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Wrong HTTP methods on API paths become HTTP 405 JSON. */
@Provider
public class ApiJaxrsNotAllowedExceptionMapper implements ExceptionMapper<NotAllowedException> {

    @Override
    public Response toResponse(NotAllowedException exception) {
        return ApiErrors.response(Response.Status.METHOD_NOT_ALLOWED.getStatusCode(),
                "Method not allowed.");
    }
}
