package com.foodtruck.api;

import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** JSON-B / entity-provider parse failures become HTTP 400 JSON. */
@Provider
public class ApiProcessingExceptionMapper implements ExceptionMapper<ProcessingException> {

    @Override
    public Response toResponse(ProcessingException exception) {
        return ApiErrors.response(Response.Status.BAD_REQUEST.getStatusCode(),
                "Request body is not valid JSON.");
    }
}
