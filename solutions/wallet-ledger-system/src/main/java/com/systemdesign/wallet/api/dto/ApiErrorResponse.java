package com.systemdesign.wallet.api.dto;

import java.time.Instant;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String errorCode,
        String message,
        String path
) {
    public static ApiErrorResponse of(int status, String errorCode, String message, String path) {
        return new ApiErrorResponse(Instant.now(), status, errorCode, message, path);
    }
}