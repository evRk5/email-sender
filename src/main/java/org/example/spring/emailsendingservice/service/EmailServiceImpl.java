package org.example.spring.emailsendingservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.spring.emailsendingservice.config.EmailProperties;
import org.example.spring.emailsendingservice.common.exceptions.EmailSendingException;
import org.example.spring.emailsendingservice.common.exceptions.EmailStatusUpdateException;
import org.example.spring.emailsendingservice.model.postgresql.EmailRepository;
import org.example.spring.emailsendingservice.common.exceptions.EmailNotFoundException;
import org.example.spring.emailsendingservice.common.mapper.EmailMapper;
import org.example.spring.emailsendingservice.dto.email.CreateEmailRequestDTO;
import org.example.spring.emailsendingservice.dto.email.EmailResponseDTO;
import org.example.spring.emailsendingservice.model.Email;
import org.example.spring.emailsendingservice.common.enums.EmailStatus;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailServiceImpl implements EmailService {
    private final EmailRepository emailRepository;
    private final EmailMapper emailMapper;
    private final JavaMailSender javaMailSender;
    private final EmailProperties properties;

    @Override
    public Page<EmailResponseDTO> getAllEmails(Pageable pageable) {
        Page<Email> emails = emailRepository.findAll(pageable);
        return emails.map(emailMapper::toResponseDTO);
    }

    @Override
    public EmailResponseDTO getEmailById(long id) {
        return emailRepository.findById(id)
                .map(emailMapper::toResponseDTO)
                .orElseThrow(EmailNotFoundException::new);
    }

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public EmailResponseDTO sendEmail(CreateEmailRequestDTO request) {
        Email email = emailMapper.toEntity(request);
        email.setFrom(properties.sender());
        email = emailRepository.save(email);

        SimpleMailMessage mailMessage = new SimpleMailMessage();
        mailMessage.setFrom(email.getFrom());
        mailMessage.setTo(email.getTo());
        mailMessage.setSentDate(Date.from(email.getDate()));
        mailMessage.setText(email.getBody());
        mailMessage.setSubject(email.getSubject());
        try {
            javaMailSender.send(mailMessage);
        } catch (MailException ex) {
            log.warn("SMTP send failed for email id {} ({})", email.getId(), ex.getClass().getSimpleName());
            recordStatus(email, EmailStatus.FAILED);
            throw new EmailSendingException(email.getId(), ex);
        }

        return emailMapper.toResponseDTO(recordStatus(email, EmailStatus.SENT));
    }

    private Email recordStatus(Email email, EmailStatus status) {
        try {
            if (emailRepository.completePendingAttempt(email.getId(), status) != 1) {
                throw new EmailStatusUpdateException(email.getId());
            }
            email.setStatus(status);
            return email;
        } catch (DataAccessException ex) {
            log.error("Could not record status {} for email id {} ({})",
                    status, email.getId(), ex.getClass().getSimpleName());
            throw new EmailStatusUpdateException(email.getId(), ex);
        }
    }
}
