package com.foodtruck.api;

import com.foodtruck.service.ConflictException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Illegal status transitions and stale versions become HTTP 409 JSON. */
@Provider
public class ApiConflictExceptionMapper implements ExceptionMapper<ConflictException> {

    @Override
    public Response toResponse(ConflictException exception) {
        return ApiErrors.response(Response.Status.CONFLICT.getStatusCode(), exception.getMessage());
    }
}
