package com.foodtruck.api;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Malformed request bodies that JAX-RS rejects before reaching a resource. */
@Provider
public class ApiBadRequestExceptionMapper implements ExceptionMapper<BadRequestException> {

    @Override
    public Response toResponse(BadRequestException exception) {
        return ApiErrors.response(Response.Status.BAD_REQUEST.getStatusCode(),
                "Request body is not valid JSON.");
    }
}
