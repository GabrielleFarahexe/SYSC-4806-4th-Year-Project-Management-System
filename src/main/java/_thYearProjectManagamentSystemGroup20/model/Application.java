package _thYearProjectManagamentSystemGroup20.model;

import jakarta.persistence.*;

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