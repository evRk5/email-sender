package org.example.spring.emailsendingservice.common.exceptions;

public class EmailStatusUpdateException extends RuntimeException {
    private final long emailId;

    public EmailStatusUpdateException(long emailId) {
        this(emailId, null);
    }

    public EmailStatusUpdateException(long emailId, Throwable cause) {
        super("Email delivery status could not be recorded. Check the attempt before retrying.", cause);
        this.emailId = emailId;
    }

    public long getEmailId() {
        return emailId;
    }
}
