package org.example.spring.emailsendingservice.service;

import java.time.Instant;
import org.example.spring.emailsendingservice.common.enums.EmailStatus;
import org.example.spring.emailsendingservice.common.exceptions.EmailStatusUpdateException;
import org.example.spring.emailsendingservice.common.mapper.EmailMapper;
import org.example.spring.emailsendingservice.config.EmailProperties;
import org.example.spring.emailsendingservice.dto.email.CreateEmailRequestDTO;
import org.example.spring.emailsendingservice.model.Email;
import org.example.spring.emailsendingservice.model.postgresql.EmailRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTests {
    @Mock
    private EmailRepository repository;
    @Mock
    private JavaMailSender mailSender;

    private EmailServiceImpl service;
    private CreateEmailRequestDTO request;

    @BeforeEach
    void createService() {
        service = new EmailServiceImpl(repository, Mappers.getMapper(EmailMapper.class), mailSender,
                new EmailProperties("sender@example.test", "email-client"));
        request = new CreateEmailRequestDTO("inbox@example.test", "Test message", "Test body");
    }

    @Test
    void neverContactsSmtpIfTheInitialWriteFails() {
        var unavailable = new DataAccessResourceFailureException("Insert failed");
        when(repository.save(any(Email.class))).thenThrow(unavailable);

        assertThatThrownBy(() -> service.sendEmail(request)).isSameAs(unavailable);
        verifyNoInteractions(mailSender);
    }

    @ParameterizedTest
    @EnumSource(value = EmailStatus.class, names = {"SENT", "FAILED"})
    void surfacesFinalWriteFailureWithoutRetryingTheSend(EmailStatus expectedStatus) {
        var unavailable = new DataAccessResourceFailureException("Status update failed");
        stubPendingInsert();
        when(repository.completePendingAttempt(1L, expectedStatus)).thenThrow(unavailable);
        if (expectedStatus == EmailStatus.FAILED) {
            doThrow(new MailSendException("Relay unavailable")).when(mailSender).send(any(SimpleMailMessage.class));
        }

        assertThatThrownBy(() -> service.sendEmail(request))
                .isInstanceOfSatisfying(EmailStatusUpdateException.class, failure -> {
                    assertThat(failure.getEmailId()).isEqualTo(1L);
                    assertThat(failure.getCause()).isSameAs(unavailable);
                });
        var operations = inOrder(repository, mailSender);
        operations.verify(repository).save(any(Email.class));
        operations.verify(mailSender).send(any(SimpleMailMessage.class));
        operations.verify(repository).completePendingAttempt(1L, expectedStatus);
        operations.verifyNoMoreInteractions();
    }

    @Test
    void surfacesACompletionConflictWithoutRetryingTheSend() {
        stubPendingInsert();
        when(repository.completePendingAttempt(1L, EmailStatus.SENT)).thenReturn(0);

        assertThatThrownBy(() -> service.sendEmail(request))
                .isInstanceOfSatisfying(EmailStatusUpdateException.class,
                        failure -> assertThat(failure.getEmailId()).isEqualTo(1L));
        var operations = inOrder(repository, mailSender);
        operations.verify(repository).save(any(Email.class));
        operations.verify(mailSender).send(any(SimpleMailMessage.class));
        operations.verify(repository).completePendingAttempt(1L, EmailStatus.SENT);
        operations.verifyNoMoreInteractions();
    }

    private void stubPendingInsert() {
        when(repository.save(any(Email.class))).thenAnswer(invocation -> {
            Email email = invocation.getArgument(0);
            email.setId(1L);
            email.setDate(Instant.parse("2026-01-01T00:00:00Z"));
            email.setStatus(EmailStatus.PENDING);
            return email;
        });
    }
}
