package org.example.spring.emailsendingservice.service;

import org.example.spring.emailsendingservice.dto.email.CreateEmailRequestDTO;
import org.example.spring.emailsendingservice.dto.email.EmailResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EmailService {
    Page<EmailResponseDTO> getAllEmails(Pageable pageable);

    EmailResponseDTO getEmailById(long id);

    EmailResponseDTO sendEmail(CreateEmailRequestDTO request);
}
