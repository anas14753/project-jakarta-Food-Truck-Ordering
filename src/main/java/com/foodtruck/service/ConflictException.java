package com.foodtruck.service;

import jakarta.ejb.ApplicationException;

/**
 * Thrown when an order cannot move to the requested status, either because the
 * transition is illegal or because the order was changed by someone else in
 * the meantime (stale version or lost optimistic-lock race).
 *
 * <p>The EJB container rolls back the current transaction when this exception
 * leaves an enterprise bean method.</p>
 */
@ApplicationException(rollback = true)
public class ConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }

    public ConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
