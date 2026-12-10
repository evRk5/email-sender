package org.example.spring.emailsendingservice.common.exceptions;

public class EmailSendingException extends RuntimeException {
    private final long emailId;

    public EmailSendingException(long emailId, Throwable cause) {
        super("Mail relay could not confirm acceptance", cause);
        this.emailId = emailId;
    }

    public long getEmailId() {
        return emailId;
    }
}
