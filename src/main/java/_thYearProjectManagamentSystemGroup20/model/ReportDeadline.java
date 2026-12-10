package _thYearProjectManagamentSystemGroup20.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.LocalDateTime;

/**
 * The single, system-wide deadline for final report submissions, set by the
 * coordinator. There is only ever one row (id = 1), so "set" and "modify" are
 * the same operation.
 */
@Entity
public class ReportDeadline {

    public static final Long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(nullable = false)
    private LocalDateTime deadline;

    private String updatedBy;

    private LocalDateTime updatedAt;

    protected ReportDeadline() {
        // required by JPA
    }

    public ReportDeadline(LocalDateTime deadline, String updatedBy) {
        update(deadline, updatedBy);
    }

    public void update(LocalDateTime deadline, String updatedBy) {
        this.deadline = deadline;
        this.updatedBy = updatedBy;
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public LocalDateTime getDeadline() { return deadline; }
    public String getUpdatedBy() { return updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
