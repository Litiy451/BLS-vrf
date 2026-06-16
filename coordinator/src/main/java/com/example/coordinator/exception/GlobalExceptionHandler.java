package com.example.coordinator.exception;

import com.example.coordinator.dto.ErrorResponse;
import com.example.coordinator.model.ErrorType;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CoordinatorException.class)
    public ResponseEntity<ErrorResponse> handleCoordinatorException(CoordinatorException ex) {
        HttpStatus status = switch (ex.getErrorType()) {
            case NODE_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case TIMEOUT -> HttpStatus.GATEWAY_TIMEOUT;
            case THRESHOLD_NOT_REACHED -> HttpStatus.BAD_GATEWAY;
            case INVALID_SHARE -> HttpStatus.BAD_GATEWAY;
            case INVALID_PROOF -> HttpStatus.BAD_GATEWAY;
            case PROBABILISTIC_NODE_FAILURE -> HttpStatus.SERVICE_UNAVAILABLE;
            case ALL_NODES_FAILED -> HttpStatus.BAD_GATEWAY;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        return build(status, ex.getErrorType(), ex.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class, IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, ErrorType.INTERNAL_ERROR, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorType.INTERNAL_ERROR, ex.getMessage());
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, ErrorType errorType, String message) {
        ErrorResponse body = new ErrorResponse(errorType.name(), message, status.value(), Instant.now());
        return ResponseEntity.status(status).body(body);
    }
}
