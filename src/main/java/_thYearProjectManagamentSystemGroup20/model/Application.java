package _thYearProjectManagamentSystemGroup20.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// A student's application to a project.
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"student_username", "project_id"}))
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String studentUsername;

    @ManyToOne(optional = false)
    private Project project;

    @Column(nullable = false)
    private LocalDateTime appliedAt;

    public enum Status { PENDING, APPROVED, CLOSED }

    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;

    public Status getStatus() { return status == null ? Status.PENDING : status; }

    @Transient
    public boolean isPending() { return getStatus() == Status.PENDING; }

    public void approve() { status = Status.APPROVED; }

    public void close() { status = Status.CLOSED; }

    protected Application() {
        // required by JPA
    }

    public Application(String studentUsername, Project project) {
        this.studentUsername = studentUsername;
        this.project = project;
        this.appliedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getStudentUsername() { return studentUsername; }
    public Project getProject() { return project; }
    public LocalDateTime getAppliedAt() { return appliedAt; }
}