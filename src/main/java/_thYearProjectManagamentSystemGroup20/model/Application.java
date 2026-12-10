package _thYearProjectManagamentSystemGroup20.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

// A student's application to a project. Each student can apply to one project.
@Entity
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String studentUsername;

    @ManyToOne(optional = false)
    private Project project;

    @Column(nullable = false)
    private LocalDateTime appliedAt;

    // The default fills in rows that existed before this column was added
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'PENDING'")
    private ApplicationStatus status = ApplicationStatus.PENDING;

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
    public void moveToDemoProject(Project demoProject) {
        this.project = demoProject;
    }

    public LocalDateTime getAppliedAt() { return appliedAt; }

    public ApplicationStatus getStatus() {
        return status == null ? ApplicationStatus.PENDING : status;
    }

    public void setStatus(ApplicationStatus status) { this.status = status; }

    public boolean isPending() { return getStatus() == ApplicationStatus.PENDING; }
    public boolean isAccepted() { return getStatus() == ApplicationStatus.ACCEPTED; }
    public boolean isRejected() { return getStatus() == ApplicationStatus.REJECTED; }
}