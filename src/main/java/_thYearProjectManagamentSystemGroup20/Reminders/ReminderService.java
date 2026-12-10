package _thYearProjectManagamentSystemGroup20.Reminders;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.StreamSupport;

@Service
public class ReminderService {

    public static final String DEFAULT_SUBJECT = "Reminder: Please Select a 4th Year Project";
    public static final String DEFAULT_MESSAGE = """
            Dear student,

            Our records show that you have not yet selected a 4th year project.
            Please browse the available projects and submit an application as soon as possible.

            Best regards,
            4th Year Project Coordinator""";

    private static final String DEMO_STUDENT_USERNAME = "student";

    private final StudentRepository studentRepository;
    private final AppUserRepository appUserRepository;
    private final ReminderMessageRepository reminderMessageRepository;

    public ReminderService(StudentRepository studentRepository,
                           AppUserRepository appUserRepository,
                           ReminderMessageRepository reminderMessageRepository) {
        this.studentRepository = studentRepository;
        this.appUserRepository = appUserRepository;
        this.reminderMessageRepository = reminderMessageRepository;
    }

    public List<Student> getUnassignedStudentsFromDb() {
        return studentRepository.findByAssigned(false);
    }

    public int sendReminders(List<Long> studentIds, String subject, String messageBody) {
        if (studentIds == null || studentIds.isEmpty()) {
            return 0;
        }

        List<Student> recipients = StreamSupport
                .stream(studentRepository.findAllById(studentIds).spliterator(), false)
                .toList();

        String finalSubject = (subject == null || subject.isBlank()) ? DEFAULT_SUBJECT : subject.trim();
        String finalBody = (messageBody == null || messageBody.isBlank()) ? DEFAULT_MESSAGE : messageBody.trim();

        List<String> sentUsernames = new ArrayList<>();
        int savedCount = 0;

        for (Student student : recipients) {
            String recipientUsername = resolveUsername(student);
            if (recipientUsername != null && !recipientUsername.isBlank()) {
                String cleanUsername = recipientUsername.trim();
                boolean alreadySent = sentUsernames.stream()
                        .anyMatch(existing -> existing.equalsIgnoreCase(cleanUsername));
                if (!alreadySent) {
                    reminderMessageRepository.save(
                            new ReminderMessage(cleanUsername, finalSubject, finalBody, "Coordinator")
                    );
                    sentUsernames.add(cleanUsername);
                    savedCount++;
                }
            }
        }
        return savedCount;
    }

    private String resolveUsername(Student student) {
        if (student == null) {
            return "";
        }
        if (student.getStudentNumber() != null && !student.getStudentNumber().isBlank()) {
            String studentNumber = student.getStudentNumber().trim();
            String matchedUsername = findUsernameByStudentNumber(studentNumber);
            if (matchedUsername != null && !matchedUsername.isBlank()) {
                return matchedUsername.trim();
            }
        }
        return DEMO_STUDENT_USERNAME;
    }

    private String findUsernameByStudentNumber(String studentNumber) {
        if (appUserRepository == null || studentNumber == null || studentNumber.isBlank()) {
            return null;
        }
        String target = studentNumber.trim();
        return StreamSupport.stream(appUserRepository.findAll().spliterator(), false)
                .filter(Objects::nonNull)
                .filter(user -> {
                    Object rawNumber = user.getStudentNumber();
                    if (rawNumber == null) {
                        return false;
                    }
                    String candidate = String.valueOf(rawNumber).trim();
                    return !candidate.isEmpty() && candidate.equalsIgnoreCase(target);
                })
                .map(AppUser::getUsername)
                .filter(username -> username != null && !username.isBlank())
                .findFirst()
                .orElse(null);
    }
}