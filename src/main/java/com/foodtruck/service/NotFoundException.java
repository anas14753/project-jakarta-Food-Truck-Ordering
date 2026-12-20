package com.foodtruck.service;

/**
 * Thrown when a requested order or other record does not exist.
 *
 * <p>It extends {@link IllegalArgumentException} so existing web servlets keep
 * treating it as invalid input, while REST exception mappers can return a
 * specific 404 response.</p>
 */
public class NotFoundException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
