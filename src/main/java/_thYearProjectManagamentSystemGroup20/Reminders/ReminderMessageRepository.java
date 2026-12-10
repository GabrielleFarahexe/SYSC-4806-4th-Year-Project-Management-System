package _thYearProjectManagamentSystemGroup20.Reminders;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReminderMessageRepository extends JpaRepository<ReminderMessage, Long> {

    List<ReminderMessage> findByRecipientEmailIgnoreCaseOrderBySentAtDesc(String recipientEmail);

    Optional<ReminderMessage> findByIdAndRecipientEmailIgnoreCase(Long id, String recipientEmail);

    long countByRecipientEmailIgnoreCaseAndReadFalse(String recipientEmail);
}