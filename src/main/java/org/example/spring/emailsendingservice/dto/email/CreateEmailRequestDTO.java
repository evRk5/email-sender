package org.example.spring.emailsendingservice.dto.email;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.AllArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@Schema(
        name = "CreateEmailRequest",
        description = "Request payload used to send an email"
)
public class CreateEmailRequestDTO {

    @Schema(
            description = "Email recipient address",
            example = "GoogleUser@gmail.com",
            requiredMode = Schema.RequiredMode.REQUIRED,
            maxLength = 254
    )
    @NotBlank
    @Email(message = "Recipient must be an email address")
    @Size(max = 254)
    @Pattern(regexp = "[^\\p{Cntrl}]+")
    private String to;

    @Schema(
            description = "Email subject",
            example = "Upcoming Event",
            requiredMode = Schema.RequiredMode.REQUIRED,
            maxLength = 255
    )
    @NotBlank
    @Size(max = 255)
    @Pattern(regexp = "[^\\p{Cntrl}]+")
    private String subject;

    @Schema(
            description = "Email body content",
            example = "Hello, this is a reminder about the upcoming event.",
            requiredMode = Schema.RequiredMode.REQUIRED,
            maxLength = 32768
    )
    @NotBlank
    @Size(max = 32768)
    @Pattern(regexp = "[^\\x00]*")
    private String body;

}
