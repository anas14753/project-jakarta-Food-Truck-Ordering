package com.foodtruck.api;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Validation failures and bad client arguments become HTTP 400 JSON. */
@Provider
public class ApiIllegalArgumentExceptionMapper implements ExceptionMapper<IllegalArgumentException> {

    @Override
    public Response toResponse(IllegalArgumentException exception) {
        return ApiErrors.response(Response.Status.BAD_REQUEST.getStatusCode(), exception.getMessage());
    }
}
