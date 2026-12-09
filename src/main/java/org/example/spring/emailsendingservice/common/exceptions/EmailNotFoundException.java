package org.example.spring.emailsendingservice.common.exceptions;

public class EmailNotFoundException extends RuntimeException {
    public EmailNotFoundException() {
        super("Email not found");
    }
}
