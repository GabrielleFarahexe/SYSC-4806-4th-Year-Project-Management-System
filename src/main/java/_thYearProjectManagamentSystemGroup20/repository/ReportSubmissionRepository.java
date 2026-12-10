package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.ReportSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReportSubmissionRepository extends JpaRepository<ReportSubmission, Long> {

    Optional<ReportSubmission> findByStudentUsername(String studentUsername);

    /** Lightweight rows for the coordinator list: does not load the file bytes. */
    List<Summary> findAllByOrderBySubmittedAtDesc();

    interface Summary {
        Long getId();
        String getStudentUsername();
        String getOriginalFilename();
        long getSizeBytes();
        LocalDateTime getSubmittedAt();
    }
}
