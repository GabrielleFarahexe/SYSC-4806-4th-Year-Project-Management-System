package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.Reminders.ReminderService;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import _thYearProjectManagamentSystemGroup20.service.CoordinatorStudentService;
import _thYearProjectManagamentSystemGroup20.service.CoordinatorStudentService.StudentRow;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final CoordinatorStudentService coordinatorStudentService;
    private final ReminderService reminderService;

    @Autowired
    public CoordinatorViewController(StudentRepository studentRepository,
                                     ProjectRepository projectRepository,
                                     CoordinatorStudentService coordinatorStudentService,
                                     ReminderService reminderService) {
        this.studentRepository = studentRepository;
        this.projectRepository = projectRepository;
        this.coordinatorStudentService = coordinatorStudentService;
        this.reminderService = reminderService;
    }

    @GetMapping("/coordinator/dashboard")
    public String index(Model model, Principal principal) {
        List<StudentRow> rows = coordinatorStudentService != null
                ? coordinatorStudentService.listStudents(false, "user")
                : List.of();
        List<StudentRow> unassignedRows = rows.stream()
                .filter(row -> !row.assigned())
                .toList();

        long totalStudents = !rows.isEmpty() ? rows.size() : studentRepository.count();
        long unassignedCount = !rows.isEmpty() ? unassignedRows.size() : studentRepository.countByAssigned(false);
        long availableProjectCount = projectRepository.countByDemoProjectAndStatus(false, ProjectStatus.ACTIVE);

        model.addAttribute("totalStudents", totalStudents);
        model.addAttribute("unassignedCount", unassignedCount);
        model.addAttribute("unassignedStudents", unassignedRows);
        model.addAttribute("availableProjectCount", availableProjectCount);
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }

        return "coordinator/dashboard";
    }

    @GetMapping("/coordinator/students")
    public String students(Model model, Principal principal) {
        List<StudentRow> students = coordinatorStudentService != null
                ? coordinatorStudentService.listStudents(false, "user")
                : List.of();
        long assignedCount = students.stream().filter(StudentRow::assigned).count();
        long unassignedCount = students.size() - assignedCount;

        model.addAttribute("students", students);
        model.addAttribute("assignedCount", assignedCount);
        model.addAttribute("unassignedCount", unassignedCount);
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }

        return "coordinator/students";
    }

    @GetMapping("/coordinator/students/unassigned")
    public String unassignedStudents(Model model, Principal principal) {
        List<Student> unassignedStudents = reminderService != null
                ? reminderService.getUnassignedStudentsFromDb()
                : List.of();
        model.addAttribute("unassignedStudents", unassignedStudents);
        if (principal != null) {
            model.addAttribute("username", principal.getName());
        }
        return "coordinator/unassigned-students";
    }

    @PostMapping("/coordinator/students/{id}/remind")
    public String sendReminder(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        int sent = reminderService != null ? reminderService.sendReminders(List.of(id), null, null) : 0;
        if (sent > 0) {
            studentRepository.findById(id).ifPresent(student -> redirectAttributes.addFlashAttribute(
                    "reminderMessage",
                    "Reminder sent to " + student.getName() + " (" + student.getEmail() + ")"
            ));
        }
        return "redirect:/coordinator/students/unassigned";
    }

    @GetMapping("/coordinator/reminders")
    public String reminders(Model model, Principal principal) {
        model.addAttribute("unassignedStudents",
                reminderService != null ? reminderService.getUnassignedStudentsFromDb() : List.of());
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

        int sentCount = reminderService != null ? reminderService.sendReminders(studentIds, subject, message) : 0;
        redirectAttributes.addFlashAttribute(
                "reminderMessage",
                "Reminder sent to " + sentCount + " student(s)."
        );
        return "redirect:/coordinator/reminders";
    }
}