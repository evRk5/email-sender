package org.example.spring.emailsendingservice.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("email")
@Validated
public record EmailProperties(
        @NotBlank @Email @Size(max = 254)
        @Pattern(regexp = "[^\\p{Cntrl}]+") String sender,
        @NotBlank String keycloakClientId
) {
}
