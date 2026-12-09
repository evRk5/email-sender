package org.example.spring.emailsendingservice.api.advice;

import lombok.extern.slf4j.Slf4j;
import org.example.spring.emailsendingservice.common.exceptions.EmailNotFoundException;
import org.example.spring.emailsendingservice.common.exceptions.EmailSendingException;
import org.example.spring.emailsendingservice.dto.ApiResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(EmailSendingException.class)
    ResponseEntity<ApiResponse<Void>> handleMailFailure(EmailSendingException ex) {
        return error(HttpStatus.BAD_GATEWAY, ex.getMessage());
    }

    @ExceptionHandler(EmailNotFoundException.class)
    ResponseEntity<ApiResponse<Void>> handleNotFound(EmailNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Unexpected request failure ({})", ex.getClass().getName());
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        HttpStatus standardStatus = HttpStatus.resolve(status.value());
        String message = standardStatus == null ? "Request failed" : standardStatus.getReasonPhrase();
        return new ResponseEntity<>(ApiResponse.error(status.value(), message), headers, status);
    }

    private ResponseEntity<ApiResponse<Void>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiResponse.error(status.value(), message));
    }
}
