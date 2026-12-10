package _thYearProjectManagamentSystemGroup20.Reminders;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Controller
public class StudentMessageController {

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

    private boolean isDemoStudentUser(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String lower = value.trim().toLowerCase();
        return lower.equals("student") || lower.equals("admin");
    }

    private void addUniqueMessages(List<ReminderMessage> target, List<ReminderMessage> source) {
        for (ReminderMessage candidate : source) {
            boolean alreadyPresent = false;
            for (ReminderMessage existing : target) {
                if (existing.getId() != null && existing.getId().equals(candidate.getId())) {
                    alreadyPresent = true;
                    break;
                }
            }
            if (!alreadyPresent) {
                target.add(candidate);
            }
        }
    }

    private List<ReminderMessage> getInboxMessages(String username) {
        if (username.isBlank()) {
            return List.of();
        }
        if (isDemoStudentUser(username)) {
            List<ReminderMessage> combined = new ArrayList<>();
            addUniqueMessages(combined,
                    reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc("student"));
            addUniqueMessages(combined,
                    reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc("admin"));
            addUniqueMessages(combined,
                    reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc(username));

            combined.sort(Comparator.comparing(ReminderMessage::getSentAt,
                    Comparator.nullsLast(Comparator.reverseOrder())));
            return combined;
        }
        return reminderMessageRepository.findByRecipientUsernameIgnoreCaseOrderBySentAtDesc(username);
    }

    private long getInboxUnreadCount(String username) {
        long count = 0;
        for (ReminderMessage msg : getInboxMessages(username)) {
            if (!msg.isRead()) {
                count++;
            }
        }
        return count;
    }

    private void markMessageReadForUser(Long messageId, String username) {
        if (username.isBlank()) {
            return;
        }
        reminderMessageRepository.findById(messageId).ifPresent(msg -> {
            String recipient = msg.getRecipientUsername() != null ? msg.getRecipientUsername().trim() : "";
            boolean isDemoMatch = isDemoStudentUser(username) && isDemoStudentUser(recipient);
            if (recipient.equalsIgnoreCase(username) || isDemoMatch) {
                msg.setRead(true);
                reminderMessageRepository.save(msg);
            }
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