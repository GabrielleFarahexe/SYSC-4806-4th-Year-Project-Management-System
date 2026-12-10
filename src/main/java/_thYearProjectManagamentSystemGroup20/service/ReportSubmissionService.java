package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.model.ReportDeadline;
import _thYearProjectManagamentSystemGroup20.model.ReportSubmission;
import _thYearProjectManagamentSystemGroup20.repository.ReportDeadlineRepository;
import _thYearProjectManagamentSystemGroup20.repository.ReportSubmissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Final report rules. The deadline is enforced here (not just in the UI), so
 * every way of reaching submit() is covered.
 */
@Service
public class ReportSubmissionService {

    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;
    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final ReportDeadlineRepository deadlineRepository;
    private final ReportSubmissionRepository submissionRepository;
    private final Clock clock;

    public ReportSubmissionService(ReportDeadlineRepository deadlineRepository,
                                   ReportSubmissionRepository submissionRepository,
                                   Clock clock) {
        this.deadlineRepository = deadlineRepository;
        this.submissionRepository = submissionRepository;
        this.clock = clock;
    }

    // ===== Deadline (coordinator) =====

    public Optional<LocalDateTime> getDeadline() {
        return deadlineRepository.findById(ReportDeadline.SINGLETON_ID).map(ReportDeadline::getDeadline);
    }

    // Sets the deadline, or changes it if one already exists
    @Transactional
    public LocalDateTime setDeadline(LocalDateTime deadline, String coordinatorUsername) {
        if (deadline == null) {
            throw new IllegalArgumentException("Please choose a deadline.");
        }
        ReportDeadline row = deadlineRepository.findById(ReportDeadline.SINGLETON_ID)
                .orElseGet(() -> new ReportDeadline(deadline, coordinatorUsername));
        row.update(deadline, coordinatorUsername);
        deadlineRepository.save(row);
        return deadline;
    }

    // Open only when a deadline exists and it has not passed. The deadline moment itself is still open.
    public boolean isOpen() {
        return getDeadline().map(d -> !LocalDateTime.now(clock).isAfter(d)).orElse(false);
    }

    // ===== Submissions (student) =====

    public Optional<ReportSubmission> getSubmission(String studentUsername) {
        return submissionRepository.findByStudentUsername(studentUsername);
    }

    // Saves (or replaces) a student's report, or throws with a message if they can't
    @Transactional
    public ReportSubmission submit(String studentUsername, String filename, byte[] content) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime deadline = getDeadline()
                .orElseThrow(() -> new IllegalStateException(
                        "Report submissions are closed: the coordinator has not set a deadline yet."));
        if (now.isAfter(deadline)) {
            throw new IllegalStateException("Report submissions are closed: the deadline has passed.");
        }

        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Please choose a file to upload.");
        }
        if (content.length > MAX_SIZE_BYTES) {
            throw new IllegalArgumentException("The report must be 10 MB or smaller.");
        }
        String cleanName = cleanFilename(filename);
        if (!cleanName.toLowerCase().endsWith(".pdf") || !startsWithPdfMagic(content)) {
            throw new IllegalArgumentException("The report must be a PDF file.");
        }

        ReportSubmission submission = submissionRepository.findByStudentUsername(studentUsername)
                .map(existing -> {
                    existing.replaceWith(cleanName, content, now);
                    return existing;
                })
                .orElseGet(() -> new ReportSubmission(studentUsername, cleanName, content, now));
        return submissionRepository.save(submission);
    }

    // ===== Coordinator view =====

    public List<ReportSubmissionRepository.Summary> listSubmissions() {
        return submissionRepository.findAllByOrderBySubmittedAtDesc();
    }

    public Optional<ReportSubmission> findById(Long id) {
        return submissionRepository.findById(id);
    }

    // Strips any path the browser sent, and caps the length
    static String cleanFilename(String filename) {
        String name = filename == null ? "" : filename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).strip();
        if (name.length() > 200) {
            name = name.substring(name.length() - 200);
        }
        return name.isEmpty() ? "report.pdf" : name;
    }

    private static boolean startsWithPdfMagic(byte[] content) {
        if (content.length < PDF_MAGIC.length) {
            return false;
        }
        for (int i = 0; i < PDF_MAGIC.length; i++) {
            if (content[i] != PDF_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }
}
