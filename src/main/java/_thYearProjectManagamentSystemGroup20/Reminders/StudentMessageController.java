package _thYearProjectManagamentSystemGroup20.Reminders;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Controller
public class StudentMessageController {

    private static final Set<String> STUDENT_DEMO_USERNAMES = Set.of("student", "admin");

    private final ReminderMessageRepository reminderMessageRepository;

    public StudentMessageController(ReminderMessageRepository reminderMessageRepository) {
        this.reminderMessageRepository = reminderMessageRepository;
    }

    private String currentUsername(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return "";
        }
        return authentication.getName().trim();
    }

    private List<ReminderMessage> getInboxMessages(String username) {
        if (username.isBlank()) {
            return List.of();
        }
        if (STUDENT_DEMO_USERNAMES.contains(username.toLowerCase())) {
            List<ReminderMessage> byStudent =
                    reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc("student");
            List<ReminderMessage> byAdmin =
                    reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc("admin");

            return Stream.concat(byStudent.stream(), byAdmin.stream())
                    .sorted(Comparator.comparing(ReminderMessage::getSentAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
        }
        return reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc(username);
    }

    private long getInboxUnreadCount(String username) {
        if (username.isBlank()) {
            return 0;
        }
        if (STUDENT_DEMO_USERNAMES.contains(username.toLowerCase())) {
            return reminderMessageRepository.countByRecipientUsernameIgnoreCaseAndReadFalse("student")
                    + reminderMessageRepository.countByRecipientUsernameIgnoreCaseAndReadFalse("admin");
        }
        return reminderMessageRepository.countByRecipientUsernameIgnoreCaseAndReadFalse(username);
    }

    private void markMessageReadForUser(Long messageId, String username) {
        if (username.isBlank()) {
            return;
        }
        if (STUDENT_DEMO_USERNAMES.contains(username.toLowerCase())) {
            reminderMessageRepository.findByIdAndRecipientUsernameIgnoreCase(messageId, "student")
                    .or(() -> reminderMessageRepository.findByIdAndRecipientUsernameIgnoreCase(messageId, "admin"))
                    .ifPresent(msg -> {
                        msg.setRead(true);
                        reminderMessageRepository.save(msg);
                    });
            return;
        }
        reminderMessageRepository.findByIdAndRecipientUsernameIgnoreCase(messageId, username)
                .ifPresent(msg -> {
                    msg.setRead(true);
                    reminderMessageRepository.save(msg);
                });
    }

    @GetMapping("/student/messages")
    public String viewMessages(Model model, Authentication authentication) {
        String username = currentUsername(authentication);

        model.addAttribute("studentUsername", username);
        model.addAttribute("messages", getInboxMessages(username));
        model.addAttribute("unreadCount", getInboxUnreadCount(username));

        return "student/messages";
    }

    @PostMapping("/student/messages/read")
    public String markAsRead(
            @RequestParam Long messageId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        String username = currentUsername(authentication);
        markMessageReadForUser(messageId, username);

        redirectAttributes.addFlashAttribute("success", "Reminder marked as read.");
        return "redirect:/student/messages";
    }
}