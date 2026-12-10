package _thYearProjectManagamentSystemGroup20.Reminders;

import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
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

    private static final String STUDENT_USERNAME = "student";

    private final StudentRepository studentRepository;
    private final ReminderMessageRepository reminderMessageRepository;

    public ReminderService(StudentRepository studentRepository,
                           ReminderMessageRepository reminderMessageRepository) {
        this.studentRepository = studentRepository;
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

        if (recipients.isEmpty()) {
            return 0;
        }

        String recipientUsername = resolveUsername(recipients.get(0));
        if (recipientUsername == null || recipientUsername.isBlank()) {
            return 0;
        }

        String finalSubject = (subject == null || subject.isBlank()) ? DEFAULT_SUBJECT : subject.trim();
        String finalBody = (messageBody == null || messageBody.isBlank()) ? DEFAULT_MESSAGE : messageBody.trim();

        reminderMessageRepository.save(
                new ReminderMessage(recipientUsername, finalSubject, finalBody, "Coordinator")
        );

        return 1;
    }

    private String resolveUsername(Student student) {
        return student != null ? STUDENT_USERNAME : "";
    }
}