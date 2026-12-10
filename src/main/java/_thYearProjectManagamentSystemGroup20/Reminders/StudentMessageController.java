package _thYearProjectManagamentSystemGroup20.Reminders;

import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class StudentMessageController {

    private final ReminderMessageRepository reminderMessageRepository;
    private final StudentRepository studentRepository;

    public StudentMessageController(
            ReminderMessageRepository reminderMessageRepository,
            StudentRepository studentRepository) {
        this.reminderMessageRepository = reminderMessageRepository;
        this.studentRepository = studentRepository;
    }

    private String resolveStudentEmail(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return "";
        }
        String loginName = authentication.getName().trim();

        return studentRepository.findByEmailIgnoreCase(loginName)
                .or(() -> studentRepository.findByStudentNumber(loginName))
                .or(() -> studentRepository.findByNameIgnoreCase(loginName))
                .map(Student::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .orElse(loginName);
    }

    @GetMapping("/student/messages")
    public String viewMessages(Model model, Authentication authentication) {
        String username = (authentication != null && authentication.getName() != null)
                ? authentication.getName().trim()
                : "";

        List<ReminderMessage> messages =
                reminderMessageRepository.findByRecipientEmailIgnoreCaseOrderBySentAtDesc(username);
        long unreadCount =
                reminderMessageRepository.countByRecipientEmailIgnoreCaseAndReadFalse(username);

        model.addAttribute("studentEmail", username);
        model.addAttribute("messages", messages);
        model.addAttribute("unreadCount", unreadCount);

        return "student/messages";
    }
    @PostMapping("/student/messages/read")
    public String markAsRead(
            @RequestParam Long messageId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        String recipientEmail = resolveStudentEmail(authentication);

        reminderMessageRepository.findByIdAndRecipientEmailIgnoreCase(messageId, recipientEmail)
                .ifPresent(msg -> {
                    msg.setRead(true);
                    reminderMessageRepository.save(msg);
                });

        redirectAttributes.addFlashAttribute("success", "Reminder marked as read.");
        return "redirect:/student/messages";
    }
}