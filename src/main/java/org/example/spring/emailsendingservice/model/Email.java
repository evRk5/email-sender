package org.example.spring.emailsendingservice.model;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.example.spring.emailsendingservice.common.enums.EmailStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Getter
@Setter
@Entity
@Table(name = "emails")
public class Email {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @jakarta.validation.constraints.Email
    @Size(max = 254)
    @Column(name = "recipient", nullable = false, length = 254)
    private String to;

    @NotBlank
    @Size(max = 255)
    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "body", columnDefinition = "TEXT")
    private String body;

    @NotBlank
    @jakarta.validation.constraints.Email
    @Size(max = 254)
    @Column(name = "sender", nullable = false, length = 254)
    private String from;

    @Column(name = "date", nullable = false)
    private Instant date;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private EmailStatus status;

    @PrePersist
    protected void onCreate() {
        if (date == null) {
            date = Instant.now().truncatedTo(ChronoUnit.MICROS);
        }
        if (status == null) {
            status = EmailStatus.PENDING;
        }
    }
}
