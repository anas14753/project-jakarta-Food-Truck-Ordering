package com.foodtruck.service;

import jakarta.ejb.ApplicationException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server-side validation failure for admin forms. Carries one message per
 * invalid field so the JSP can show each error next to its input.
 */
@ApplicationException(rollback = true)
public class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super(firstMessage(errors));
        this.errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
    }

    private static String firstMessage(Map<String, String> errors) {
        if (errors == null || errors.isEmpty()) {
            return "Validation failed.";
        }
        return errors.values().iterator().next();
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
