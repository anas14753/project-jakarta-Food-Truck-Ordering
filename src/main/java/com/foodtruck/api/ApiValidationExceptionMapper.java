package com.foodtruck.api;

import com.foodtruck.service.ValidationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Bean/field validation failures become HTTP 400 JSON. */
@Provider
public class ApiValidationExceptionMapper implements ExceptionMapper<ValidationException> {

    @Override
    public Response toResponse(ValidationException exception) {
        return ApiErrors.response(Response.Status.BAD_REQUEST.getStatusCode(), exception.getMessage());
    }
}
