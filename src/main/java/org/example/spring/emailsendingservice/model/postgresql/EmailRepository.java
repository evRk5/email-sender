package org.example.spring.emailsendingservice.model.postgresql;

import org.example.spring.emailsendingservice.model.Email;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmailRepository extends JpaRepository<Email, Long> {
}
