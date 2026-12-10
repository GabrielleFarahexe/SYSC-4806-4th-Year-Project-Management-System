package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.Reminders.ReminderService;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import _thYearProjectManagamentSystemGroup20.service.CoordinatorStudentService;
import _thYearProjectManagamentSystemGroup20.service.CoordinatorStudentService.StudentRow;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
public class CoordinatorViewController {
    private final StudentRepository studentRepository;
    private final ProjectRepository projectRepository;
    private final ReminderService reminderService;

    public CoordinatorViewController(StudentRepository studentRepository,
                                     ProjectRepository projectRepository,
                                     ReminderService reminderService) {
        this.studentRepository = studentRepository;
        this.projectRepository = projectRepository;
        this.reminderService = reminderService;
    private final CoordinatorStudentService roster;

    public CoordinatorViewController(StudentRepository studentRepository, ProjectRepository projectRepository,
                                     CoordinatorStudentService roster) {
        this.studentRepository = studentRepository;
        this.projectRepository = projectRepository;
        this.roster = roster;
    }

    @GetMapping("/coordinator/dashboard")
    public String index(Model model, Principal principal) {
        boolean demo = isDemo(principal);
        List<StudentRow> students = roster.listStudents(demo, username(principal));
        List<StudentRow> unassignedStudents = students.stream().filter(student -> !student.assigned()).toList();
        long availableProjectCount = projectRepository.countByDemoProjectAndStatus(demo, ProjectStatus.ACTIVE);

        model.addAttribute("presentationsScheduled", projectRepository.countByDemoProjectAndPresentationSlotIsNotNull(demo));
        model.addAttribute("totalStudents", (long) students.size());
        model.addAttribute("unassignedCount", (long) unassignedStudents.size());
        model.addAttribute("unassignedStudents", unassignedStudents);
        model.addAttribute("availableProjectCount", availableProjectCount);
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }

        return "coordinator/dashboard";
    }

    @GetMapping("/coordinator/students")
    public String students(Model model, Principal principal) {
        List<StudentRow> students = roster.listStudents(isDemo(principal), username(principal));
        long assignedCount = students.stream().filter(StudentRow::assigned).count();

        model.addAttribute("students", students);
        model.addAttribute("assignedCount", assignedCount);
        model.addAttribute("unassignedCount", students.size() - assignedCount);
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }

        return "coordinator/students";
    }

    @GetMapping("/coordinator/students/unassigned")
    public String unassignedStudents(Model model, Principal principal) {
        model.addAttribute("unassignedStudents", roster.listStudents(isDemo(principal), username(principal))
                .stream().filter(student -> !student.assigned()).toList());
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }
        return "coordinator/unassigned-students";
    }

    @PostMapping("/coordinator/students/{id}/remind")
    public String sendReminder(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        int sent = reminderService.sendReminders(List.of(id), null, null);
        if (sent > 0) {
            studentRepository.findById(id).ifPresent(student -> redirectAttributes.addFlashAttribute(
                    "reminderMessage",
                    "Message sent to " + student.getName() + " (" + student.getEmail() + ")"
            ));
        }
        return "redirect:/coordinator/students/unassigned";
    }

    @GetMapping("/coordinator/reminders")
    public String reminders(Model model, Principal principal) {
        model.addAttribute("unassignedStudents", reminderService.getUnassignedStudentsFromDb());
        model.addAttribute("subject", ReminderService.DEFAULT_SUBJECT);
        model.addAttribute("message", ReminderService.DEFAULT_MESSAGE);
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }
        return "coordinator/reminders";
    }

    @PostMapping("/coordinator/reminders")
    public String sendBulkReminders(@RequestParam(name = "studentIds", required = false) List<Long> studentIds,
                                    @RequestParam(name = "subject", required = false) String subject,
                                    @RequestParam(name = "message", required = false) String message,
                                    RedirectAttributes redirectAttributes) {
        if (studentIds == null || studentIds.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please select at least one student.");
            redirectAttributes.addFlashAttribute("subject", subject);
            redirectAttributes.addFlashAttribute("message", message);
            return "redirect:/coordinator/reminders";
        }

        int sentCount = reminderService.sendReminders(studentIds, subject, message);
        redirectAttributes.addFlashAttribute(
                "reminderMessage",
                "Message sent to " + sentCount + " student(s)."
        );
        return "redirect:/coordinator/reminders";
    }
}
    public String sendReminder(@PathVariable Long id, RedirectAttributes redirectAttributes, Principal principal) {
        if (!isDemo(principal)) {
            studentRepository.findById(id).filter(student -> !roster.isSample(student)).ifPresent(student -> redirectAttributes.addFlashAttribute("reminderMessage",
                    "Reminder sent to " + student.getName() + " (" + student.getEmail() + ")"));
        }
        return "redirect:/coordinator/students/unassigned";
    }
    private String username(Principal principal) {
        return principal == null ? null : principal.getName();
    }

    private boolean isDemo(Principal principal) {
        return principal instanceof Authentication authentication
                && AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains("ROLE_ADMIN");
    }
}
