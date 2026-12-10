package _thYearProjectManagamentSystemGroup20.model;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.EnumSet;
import java.util.Set;

import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A 4th year project topic offered by a professor. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "unique_professor_slot_per_mode",
        columnNames = {"owner_username", "presentation_slot", "demo_project"}))
public class Project {
    public static final String DEMO_OWNER = "admin";

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean demoProject;

    public boolean isDemoProject() {
        return demoProject;
    }

    public void markAsDemoProject() {
        demoProject = true;
    }


    @Id
    @GeneratedValue
    private Long id;

    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long version;

    private String presentationSlot;

    public String getPresentationSlot() {
        return presentationSlot;
    }

    public void assignPresentationSlot(String presentationSlot) {
        this.presentationSlot = presentationSlot;
    }

    @NotBlank(message = "Title is required")
    @Size(max = 150, message = "Title must be at most 150 characters")
    private String title;

    @NotBlank(message = "Description is required")
    @Size(max = 2000, message = "Description must be at most 2000 characters")
    @Column(length = 2000)
    private String description;

    /** Empty set = open to all programs. */
    @ElementCollection(fetch = FetchType.EAGER)
    @Enumerated(EnumType.STRING)
    private Set<Program> programRestrictions = EnumSet.noneOf(Program.class);

    @NotNull(message = "Number of students is required")
    @Min(value = 1, message = "At least 1 student is required")
    @Max(value = 10, message = "At most 10 students")
    private Integer requiredStudents;

    @Enumerated(EnumType.STRING)
    private ProjectStatus status = ProjectStatus.ACTIVE;

    public String getPresentationSlotLabel() {
        if (presentationSlot == null) {
            return null;
        }
        String[] parts = presentationSlot.split("_");
        return DayOfWeek.valueOf(parts[0]).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + parts[1] + ":00";
    }

    private LocalDateTime createdAt;

    /** Username of the professor who created the project. */
    private String ownerUsername;

    public Project() {
    }

    public Project(String title, String description, Set<Program> programRestrictions, Integer requiredStudents) {
        this.title = title;
        this.description = description;
        setProgramRestrictions(programRestrictions);
        this.requiredStudents = requiredStudents;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public boolean isOpenToAllPrograms() {
        return programRestrictions == null || programRestrictions.isEmpty();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Set<Program> getProgramRestrictions() {
        return programRestrictions;
    }

    public void setProgramRestrictions(Set<Program> programRestrictions) {
        this.programRestrictions = (programRestrictions == null || programRestrictions.isEmpty())
                ? EnumSet.noneOf(Program.class)
                : EnumSet.copyOf(programRestrictions);
    }

    public Integer getRequiredStudents() {
        return requiredStudents;
    }

    public void setRequiredStudents(Integer requiredStudents) {
        this.requiredStudents = requiredStudents;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public void setStatus(ProjectStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void setOwnerUsername(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }
}