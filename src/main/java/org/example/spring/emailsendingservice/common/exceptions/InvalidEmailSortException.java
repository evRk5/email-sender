package org.example.spring.emailsendingservice.common.exceptions;

public class InvalidEmailSortException extends RuntimeException {
    private final String field;

    public InvalidEmailSortException(String field) {
        super("Unsupported email sort field: " + field);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
