package org.example.spring.emailsendingservice.common.exceptions;

public class EmailSendingException extends RuntimeException {

    public EmailSendingException(Throwable cause) {
        super("Mail relay could not confirm acceptance", cause);
    }
}
