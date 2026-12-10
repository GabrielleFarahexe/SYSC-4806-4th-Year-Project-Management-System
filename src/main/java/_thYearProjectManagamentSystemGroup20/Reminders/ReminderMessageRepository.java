package _thYearProjectManagamentSystemGroup20.Reminders;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReminderMessageRepository extends JpaRepository<ReminderMessage, Long> {

    List<ReminderMessage> findByRecipientUsernameIgnoreCaseOrderBySentAtDesc(String recipientUsername);

    Optional<ReminderMessage> findByIdAndRecipientUsernameIgnoreCase(Long id, String recipientUsername);

    long countByRecipientUsernameIgnoreCaseAndReadFalse(String recipientUsername);
}