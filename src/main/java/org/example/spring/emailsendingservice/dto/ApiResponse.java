package org.example.spring.emailsendingservice.dto;

import java.time.Instant;

public record ApiResponse<T>(boolean success, int statusCode, String message, T data, Instant timestamp) {
    public static ApiResponse<Void> error(int statusCode, String message) {
        return new ApiResponse<>(false, statusCode, message, null, Instant.now());
    }
}
