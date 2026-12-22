package com.example.wallet.shared.domain.exception;

/**
 * 400: input rejected by an explicit business validation. Its message is written for the client and is returned
 * as the {@code ProblemDetail} detail. Any other {@link IllegalArgumentException} (from a library or a bug) is
 * answered with a generic message instead, so internal text never leaks.
 */
public class InvalidInputException extends IllegalArgumentException {

    public InvalidInputException(String message) {
        super(message);
    }
}
