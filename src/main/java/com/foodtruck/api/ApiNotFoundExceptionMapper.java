package com.foodtruck.api;

import com.foodtruck.service.NotFoundException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** A missing order (or other missing record) becomes HTTP 404 JSON. */
@Provider
public class ApiNotFoundExceptionMapper implements ExceptionMapper<NotFoundException> {

    @Override
    public Response toResponse(NotFoundException exception) {
        return ApiErrors.response(Response.Status.NOT_FOUND.getStatusCode(), exception.getMessage());
    }
}
