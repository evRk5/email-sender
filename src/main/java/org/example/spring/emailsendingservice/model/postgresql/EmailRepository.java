package org.example.spring.emailsendingservice.model.postgresql;

import org.example.spring.emailsendingservice.model.Email;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

@Repository
public interface EmailRepository extends JpaRepository<Email, Long> {
    @Modifying
    @Transactional
    @Query("update Email e set e.status = :status where e.id = :id and e.status = org.example.spring.emailsendingservice.common.enums.EmailStatus.PENDING")
    int completePendingAttempt(@Param("id") long id, @Param("status") org.example.spring.emailsendingservice.common.enums.EmailStatus status);
}
