package com.portfolio.ledger.interfaces.http;

import com.portfolio.ledger.application.dto.ApiErrorResponse;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.exception.DomainException;
import com.portfolio.ledger.domain.exception.DistributedLockAcquisitionException;
import com.portfolio.ledger.domain.exception.DuplicateRequestInFlightException;
import com.portfolio.ledger.domain.exception.InsufficientFundsException;
import com.portfolio.ledger.domain.exception.InvalidAmountException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(AccountNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(payload("ACCOUNT_NOT_FOUND", exception.getMessage(), HttpStatus.NOT_FOUND));
    }

    @ExceptionHandler(DuplicateRequestInFlightException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateRequestInFlightException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(payload("IDEMPOTENCY_IN_FLIGHT", exception.getMessage(), HttpStatus.CONFLICT));
    }

    @ExceptionHandler(InvalidAmountException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAmount(InvalidAmountException exception) {
        return ResponseEntity.badRequest().body(payload("INVALID_AMOUNT", exception.getMessage(), HttpStatus.BAD_REQUEST));
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ApiErrorResponse> handleInsufficientFunds(InsufficientFundsException exception) {
        return ResponseEntity.unprocessableEntity().body(payload("INSUFFICIENT_FUNDS", exception.getMessage(), HttpStatus.UNPROCESSABLE_ENTITY));
    }

    @ExceptionHandler(DistributedLockAcquisitionException.class)
    public ResponseEntity<ApiErrorResponse> handleDistributedLock(DistributedLockAcquisitionException exception) {
        return ResponseEntity.status(HttpStatus.LOCKED).body(payload("ACCOUNT_LOCK_BUSY", exception.getMessage(), HttpStatus.LOCKED));
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiErrorResponse> handleDomain(DomainException exception) {
        return ResponseEntity.badRequest().body(payload("DOMAIN_ERROR", exception.getMessage(), HttpStatus.BAD_REQUEST));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorResponse> handleOptimisticLock(ObjectOptimisticLockingFailureException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(payload("OPTIMISTIC_LOCK_CONFLICT", "The account changed during processing. Retry the operation.", HttpStatus.CONFLICT));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        List<String> details = exception.getBindingResult().getFieldErrors()
                .stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .toList();
        return ResponseEntity.badRequest().body(payload("VALIDATION_ERROR", "Request validation failed.", HttpStatus.BAD_REQUEST, details));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception exception) {
        log.error("Unhandled application error.", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(payload("INTERNAL_ERROR", "An unexpected error occurred while processing the request.", HttpStatus.INTERNAL_SERVER_ERROR));
    }

    private ApiErrorResponse payload(String code, String message, HttpStatus status) {
        return payload(code, message, status, List.of());
    }

    private ApiErrorResponse payload(String code, String message, HttpStatus status, List<String> details) {
        return new ApiErrorResponse(
                Instant.now(),
                status.value(),
                code,
                message,
                MDC.get(RequestCorrelationFilter.REQUEST_ID_KEY),
                details
        );
    }
}
