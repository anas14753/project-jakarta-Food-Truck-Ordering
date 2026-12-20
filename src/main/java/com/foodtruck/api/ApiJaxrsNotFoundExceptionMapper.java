package com.foodtruck.api;

import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Unknown API paths become HTTP 404 JSON instead of an empty container response. */
@Provider
public class ApiJaxrsNotFoundExceptionMapper implements ExceptionMapper<NotFoundException> {

    @Override
    public Response toResponse(NotFoundException exception) {
        return ApiErrors.response(Response.Status.NOT_FOUND.getStatusCode(), "Not found.");
    }
}
