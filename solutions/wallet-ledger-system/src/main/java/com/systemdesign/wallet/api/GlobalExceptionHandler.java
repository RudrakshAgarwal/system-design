package com.systemdesign.wallet.api;

import com.systemdesign.wallet.api.dto.ApiErrorResponse;
import com.systemdesign.wallet.domain.exception.AccountFrozenException;
import com.systemdesign.wallet.domain.exception.ConcurrentRequestException;
import com.systemdesign.wallet.domain.exception.HoldNotFoundException;
import com.systemdesign.wallet.domain.exception.IdempotencyConflictException;
import com.systemdesign.wallet.domain.exception.InsufficientBalanceException;
import com.systemdesign.wallet.domain.exception.InvalidAmountException;
import com.systemdesign.wallet.domain.exception.InvalidHoldStateException;
import com.systemdesign.wallet.domain.exception.InvalidOperationException;
import com.systemdesign.wallet.domain.exception.UnbalancedJournalException;
import com.systemdesign.wallet.domain.exception.WalletAlreadyExistsException;
import com.systemdesign.wallet.domain.exception.WalletDomainException;
import com.systemdesign.wallet.domain.exception.WalletNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({WalletNotFoundException.class, HoldNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(WalletDomainException ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getErrorCode(), ex.getMessage(), req);
    }

    @ExceptionHandler({
            WalletAlreadyExistsException.class,
            IdempotencyConflictException.class,
            ConcurrentRequestException.class,
            InvalidHoldStateException.class
    })
    public ResponseEntity<ApiErrorResponse> handleConflict(WalletDomainException ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.CONFLICT, ex.getErrorCode(), ex.getMessage(), req);
    }

    @ExceptionHandler({InsufficientBalanceException.class, UnbalancedJournalException.class})
    public ResponseEntity<ApiErrorResponse> handleUnprocessable(WalletDomainException ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.UNPROCESSABLE_ENTITY, ex.getErrorCode(), ex.getMessage(), req);
    }

    @ExceptionHandler(AccountFrozenException.class)
    public ResponseEntity<ApiErrorResponse> handleLocked(AccountFrozenException ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.LOCKED, ex.getErrorCode(), ex.getMessage(), req);
    }

    @ExceptionHandler({InvalidAmountException.class, InvalidOperationException.class})
    public ResponseEntity<ApiErrorResponse> handleDomainBadRequest(WalletDomainException ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage(), req);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", ex.getMessage(), req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return buildResponse(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", details, req);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ApiErrorResponse> handleMalformedInput(Exception ex, HttpServletRequest req) {
        return buildResponse(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", ex.getMessage(), req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Unhandled exception at path={}", req.getRequestURI(), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred", req);
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(HttpStatus status,
                                                           String errorCode,
                                                           String message,
                                                           HttpServletRequest req) {
        return ResponseEntity.status(status)
                .body(ApiErrorResponse.of(status.value(), errorCode, message, req.getRequestURI()));
    }
}
