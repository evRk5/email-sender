package org.example.spring.emailsendingservice.dto.email;

import org.example.spring.emailsendingservice.common.enums.EmailStatus;
import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(
        name = "EmailResponse",
        description = "Response containing information about a sent email"
)
public record EmailResponseDTO(

        @Schema(
                description = "Unique identifier of the email",
                example = "123"
        )
        Long id,

        @Schema(
                description = "Email recipient address",
                example = "GoogleUser@gmail.com"
        )
        String recipient,

        @Schema(
                description = "Email subject",
                example = "Upcoming Event"
        )
        String subject,

        @Schema(
                description = "Email body content",
                example = "Hello, this is a reminder about the upcoming event."
        )
        String body,

        @Schema(
                description = "Email sender address",
                example = "noreply@example.com"
        )
        String sender,

        @Schema(
                description = "Current status of the email",
                example = "SENT"
        )
        EmailStatus status,

        @Schema(
                description = "Date and time when the email was created or sent",
                example = "2026-10-03T12:30:00Z"
        )
        Instant date
) {
}
