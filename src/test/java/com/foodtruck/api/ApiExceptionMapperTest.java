package com.foodtruck.api;

import com.foodtruck.service.ConflictException;
import com.foodtruck.service.NotFoundException;
import com.foodtruck.service.ValidationException;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ApiExceptionMapperTest {

    private static void assertError(Response response, int status, String message) {
        assertEquals(status, response.getStatus());
        ErrorDto body = assertInstanceOf(ErrorDto.class, response.getEntity());
        assertEquals(message, body.getError());
    }

    @Test
    void illegalArgumentAndValidationBecome400() {
        assertError(new ApiIllegalArgumentExceptionMapper()
                .toResponse(new IllegalArgumentException("bad quantity")), 400, "bad quantity");
        assertError(new ApiValidationExceptionMapper()
                .toResponse(new ValidationException(Map.of("price", "Price is required."))),
                400, "Price is required.");
    }

    @Test
    void notFoundBecomes404() {
        assertError(new ApiNotFoundExceptionMapper()
                .toResponse(new NotFoundException("Order P-9999 was not found.")),
                404, "Order P-9999 was not found.");
    }

    @Test
    void conflictBecomes409() {
        assertError(new ApiConflictExceptionMapper()
                .toResponse(new ConflictException("stale version")),
                409, "stale version");
    }

    @Test
    void malformedJsonBecomes400() {
        assertError(new ApiBadRequestExceptionMapper()
                .toResponse(new BadRequestException()), 400, "Request body is not valid JSON.");
        assertError(new ApiProcessingExceptionMapper()
                .toResponse(new ProcessingException("bad json")),
                400, "Request body is not valid JSON.");
    }

    @Test
    void wrongMethodBecomes405() {
        assertError(new ApiJaxrsNotAllowedExceptionMapper()
                .toResponse(new jakarta.ws.rs.NotAllowedException("DELETE")),
                405, "Method not allowed.");
    }

    @Test
    void unknownApiPathBecomesGenericJson404() {
        assertError(new ApiJaxrsNotFoundExceptionMapper()
                .toResponse(new jakarta.ws.rs.NotFoundException()),
                404, "Not found.");
    }

    @Test
    void emptyMessageFallsBackToGenericError() {
        assertError(new ApiIllegalArgumentExceptionMapper()
                .toResponse(new IllegalArgumentException("  ")),
                400, "Request failed.");
    }
}
