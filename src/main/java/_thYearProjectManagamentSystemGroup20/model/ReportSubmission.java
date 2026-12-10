package _thYearProjectManagamentSystemGroup20.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * A student's final report. Each student has at most one; uploading again
 * before the deadline replaces it. The file is stored in the database (bytea on
 * PostgreSQL) because the Azure app's local disk is not persistent.
 */
@Entity
public class ReportSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String studentUsername;

    @Column(nullable = false)
    private String originalFilename;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(nullable = false, length = 10_485_760)
    private byte[] content;

    protected ReportSubmission() {
        // required by JPA
    }

    public ReportSubmission(String studentUsername, String originalFilename, byte[] content, LocalDateTime submittedAt) {
        this.studentUsername = studentUsername;
        replaceWith(originalFilename, content, submittedAt);
    }

    /** Re-upload before the deadline: keep the row, swap the file. */
    public void replaceWith(String originalFilename, byte[] content, LocalDateTime submittedAt) {
        this.originalFilename = originalFilename;
        this.content = content;
        this.sizeBytes = content.length;
        this.submittedAt = submittedAt;
    }

    public Long getId() { return id; }
    public String getStudentUsername() { return studentUsername; }
    public String getOriginalFilename() { return originalFilename; }
    public long getSizeBytes() { return sizeBytes; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public byte[] getContent() { return content; }
}
