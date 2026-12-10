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

    private final StudentRepository studentRepository;
    private final MessageRepository messageRepository;
    private final ReminderMessageRepository reminderMessageRepository;

    public ReminderService(StudentRepository studentRepository,
                           MessageRepository messageRepository,
                           ReminderMessageRepository reminderMessageRepository) {
        this.studentRepository = studentRepository;
        this.messageRepository = messageRepository;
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

        for (Student student : recipients) {
            messageRepository.save(new Message(student, "Coordinator", finalSubject, finalBody));

            String target = (student.getEmail() != null && !student.getEmail().isBlank())
                    ? student.getEmail().trim()
                    : student.getName();
            reminderMessageRepository.save(new ReminderMessage(target, finalSubject, finalBody, "Coordinator"));

            if (!"student".equalsIgnoreCase(target)) {
                reminderMessageRepository.save(new ReminderMessage("student", finalSubject, finalBody, "Coordinator"));
            }
        }
        return recipients.size();
    }

    public List<Message> getMessagesForStudent(Long studentId) {
        return messageRepository.findByStudentIdOrderBySentAtDesc(studentId);
    }
}