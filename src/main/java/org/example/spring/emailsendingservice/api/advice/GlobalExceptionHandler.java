package org.example.spring.emailsendingservice.api.advice;

import lombok.extern.slf4j.Slf4j;
import org.example.spring.emailsendingservice.common.exceptions.EmailNotFoundException;
import org.example.spring.emailsendingservice.common.exceptions.EmailSendingException;
import org.example.spring.emailsendingservice.common.exceptions.EmailStatusUpdateException;
import org.example.spring.emailsendingservice.common.exceptions.InvalidEmailSortException;
import org.example.spring.emailsendingservice.dto.ApiResponse;
import org.example.spring.emailsendingservice.dto.FieldViolation;
import org.example.spring.emailsendingservice.dto.email.EmailAttemptReference;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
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
    ResponseEntity<ApiResponse<?>> handleMailFailure(EmailSendingException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiResponse.error(HttpStatus.BAD_GATEWAY.value(), ex.getMessage(),
                        new EmailAttemptReference(ex.getEmailId())));
    }

    @ExceptionHandler(EmailStatusUpdateException.class)
    ResponseEntity<ApiResponse<EmailAttemptReference>> handleStatusUpdateFailure(EmailStatusUpdateException ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(HttpStatus.INTERNAL_SERVER_ERROR.value(), ex.getMessage(),
                        new EmailAttemptReference(ex.getEmailId())));
    }

    @ExceptionHandler(InvalidEmailSortException.class)
    ResponseEntity<ApiResponse<Void>> handleInvalidSort(InvalidEmailSortException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                   HttpHeaders headers,
                                                                   HttpStatusCode status,
                                                                   WebRequest request) {
        var violations = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
        return new ResponseEntity<>(ApiResponse.error(HttpStatus.BAD_REQUEST.value(),
                "Request validation failed", violations.isEmpty() ? null : violations.getFirst()),
                headers, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiResponse<?>> handleConstraintViolation(ConstraintViolationException ex) {
        var violations = ex.getConstraintViolations().stream()
                .map(error -> new FieldViolation(error.getPropertyPath().toString(), error.getMessage()))
                .toList();
        return ResponseEntity.badRequest().body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(),
                "Request validation failed", violations.isEmpty() ? null : violations.getFirst()));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        return new ResponseEntity<>(ApiResponse.error(HttpStatus.BAD_REQUEST.value(),
                "Request body is invalid"), headers, HttpStatus.BAD_REQUEST);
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
