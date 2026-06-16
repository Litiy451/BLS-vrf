package com.example.coordinator.exception;

import com.example.coordinator.model.ErrorType;

public class CoordinatorException extends RuntimeException {

    private final ErrorType errorType;

    public CoordinatorException(ErrorType errorType, String message) {
        super(message);
        this.errorType = errorType;
    }

    public CoordinatorException(ErrorType errorType, String message, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
    }

    public ErrorType getErrorType() {
        return errorType;
    }
}
