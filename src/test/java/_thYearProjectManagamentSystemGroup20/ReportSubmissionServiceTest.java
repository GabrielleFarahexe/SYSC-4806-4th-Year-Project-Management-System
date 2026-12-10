package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.ReportDeadline;
import _thYearProjectManagamentSystemGroup20.model.ReportSubmission;
import _thYearProjectManagamentSystemGroup20.repository.ReportDeadlineRepository;
import _thYearProjectManagamentSystemGroup20.repository.ReportSubmissionRepository;
import _thYearProjectManagamentSystemGroup20.service.ReportSubmissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Unit tests: repositories are Mockito mocks and the clock is fixed, so no database or real time is needed
@ExtendWith(MockitoExtension.class)
class ReportSubmissionServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 12, 0);

    @Mock
    private ReportDeadlineRepository deadlineRepository;

    @Mock
    private ReportSubmissionRepository submissionRepository;

    private ReportSubmissionService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new ReportSubmissionService(deadlineRepository, submissionRepository, clock);
    }

    private static byte[] pdf() {
        return "%PDF-1.7 fake report".getBytes(StandardCharsets.US_ASCII);
    }

    private void deadlineIs(LocalDateTime deadline) {
        when(deadlineRepository.findById(ReportDeadline.SINGLETON_ID))
                .thenReturn(Optional.of(new ReportDeadline(deadline, "coordinator")));
    }

    // ===== Setting the deadline =====

    @Test
    void coordinatorCanSetADeadline() {
        when(deadlineRepository.findById(ReportDeadline.SINGLETON_ID)).thenReturn(Optional.empty());
        LocalDateTime deadline = NOW.plusDays(7);

        service.setDeadline(deadline, "coordinator");

        verify(deadlineRepository).save(argThat(d ->
                d.getDeadline().equals(deadline) && d.getUpdatedBy().equals("coordinator")
                        && d.getId().equals(ReportDeadline.SINGLETON_ID)));
    }

    @Test
    void settingADeadlineAgainModifiesTheExistingRow() {
        ReportDeadline existing = new ReportDeadline(NOW.plusDays(1), "coordinator");
        when(deadlineRepository.findById(ReportDeadline.SINGLETON_ID)).thenReturn(Optional.of(existing));

        service.setDeadline(NOW.plusDays(10), "admin");

        assertEquals(NOW.plusDays(10), existing.getDeadline());
        assertEquals("admin", existing.getUpdatedBy());
        verify(deadlineRepository).save(existing);
    }

    @Test
    void deadlineIsRequired() {
        assertThrows(IllegalArgumentException.class, () -> service.setDeadline(null, "coordinator"));
        verify(deadlineRepository, never()).save(any());
    }

    // ===== Open / closed =====

    @Test
    void submissionsAreClosedUntilADeadlineIsSet() {
        when(deadlineRepository.findById(ReportDeadline.SINGLETON_ID)).thenReturn(Optional.empty());

        assertFalse(service.isOpen());
    }

    @Test
    void openBeforeDeadlineAndClosedAfter() {
        deadlineIs(NOW.plusMinutes(1));
        assertTrue(service.isOpen());

        deadlineIs(NOW.minusMinutes(1));
        assertFalse(service.isOpen());
    }

    @Test
    void deadlineMomentItselfIsStillOpen() {
        deadlineIs(NOW);

        assertTrue(service.isOpen());
    }

    // ===== Submitting =====

    @Test
    void studentCanSubmitBeforeDeadline() {
        deadlineIs(NOW.plusDays(1));
        when(submissionRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(submissionRepository.save(any(ReportSubmission.class))).thenAnswer(call -> call.getArgument(0));

        ReportSubmission saved = service.submit("student", "final.pdf", pdf());

        assertEquals("student", saved.getStudentUsername());
        assertEquals("final.pdf", saved.getOriginalFilename());
        assertEquals(NOW, saved.getSubmittedAt());
        assertEquals(pdf().length, saved.getSizeBytes());
    }

    @Test
    void studentCanSubmitExactlyAtTheDeadline() {
        deadlineIs(NOW);
        when(submissionRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(submissionRepository.save(any(ReportSubmission.class))).thenAnswer(call -> call.getArgument(0));

        assertNotNull(service.submit("student", "final.pdf", pdf()));
    }

    @Test
    void submissionAfterDeadlineIsRejected() {
        deadlineIs(NOW.minusSeconds(1));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.submit("student", "final.pdf", pdf()));

        assertEquals("Report submissions are closed: the deadline has passed.", e.getMessage());
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void submissionIsRejectedWhenNoDeadlineIsSet() {
        when(deadlineRepository.findById(ReportDeadline.SINGLETON_ID)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> service.submit("student", "final.pdf", pdf()));
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void resubmittingBeforeDeadlineReplacesThePreviousReport() {
        deadlineIs(NOW.plusDays(1));
        ReportSubmission existing = new ReportSubmission("student", "old.pdf", pdf(), NOW.minusDays(1));
        when(submissionRepository.findByStudentUsername("student")).thenReturn(Optional.of(existing));
        when(submissionRepository.save(existing)).thenReturn(existing);

        service.submit("student", "new.pdf", pdf());

        assertEquals("new.pdf", existing.getOriginalFilename());
        assertEquals(NOW, existing.getSubmittedAt());
    }

    @Test
    void resubmittingAfterDeadlineLeavesTheOriginalReportUntouched() {
        deadlineIs(NOW.minusHours(1));
        ReportSubmission existing = new ReportSubmission("student", "old.pdf", pdf(), NOW.minusDays(1));
        lenient().when(submissionRepository.findByStudentUsername("student")).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class, () -> service.submit("student", "new.pdf", pdf()));

        assertEquals("old.pdf", existing.getOriginalFilename());
        verify(submissionRepository, never()).save(any());
    }

    // ===== File validation =====

    @Test
    void emptyFileIsRejected() {
        deadlineIs(NOW.plusDays(1));

        assertThrows(IllegalArgumentException.class, () -> service.submit("student", "final.pdf", new byte[0]));
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void nonPdfFilenameIsRejected() {
        deadlineIs(NOW.plusDays(1));

        assertThrows(IllegalArgumentException.class, () -> service.submit("student", "final.docx", pdf()));
    }

    @Test
    void fileThatIsNotReallyAPdfIsRejected() {
        deadlineIs(NOW.plusDays(1));
        byte[] notPdf = "just text".getBytes(StandardCharsets.US_ASCII);

        assertThrows(IllegalArgumentException.class, () -> service.submit("student", "final.pdf", notPdf));
    }

    @Test
    void oversizedFileIsRejected() {
        deadlineIs(NOW.plusDays(1));
        byte[] big = new byte[(int) ReportSubmissionService.MAX_SIZE_BYTES + 1];
        System.arraycopy(pdf(), 0, big, 0, pdf().length);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.submit("student", "final.pdf", big));
        assertEquals("The report must be 10 MB or smaller.", e.getMessage());
    }

    @Test
    void closedDeadlineIsReportedBeforeFileProblems() {
        deadlineIs(NOW.minusDays(1));

        assertThrows(IllegalStateException.class, () -> service.submit("student", "final.docx", new byte[0]));
    }

    @Test
    void uploadedFilenameHasItsPathStripped() {
        deadlineIs(NOW.plusDays(1));
        when(submissionRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(submissionRepository.save(any(ReportSubmission.class))).thenAnswer(call -> call.getArgument(0));

        ReportSubmission saved = service.submit("student", "C:\\Users\\me\\..\\final.pdf", pdf());

        assertEquals("final.pdf", saved.getOriginalFilename());
    }
}
