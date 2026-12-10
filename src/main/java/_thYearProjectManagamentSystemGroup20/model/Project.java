package _thYearProjectManagamentSystemGroup20.model;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A 4th year project topic offered by a professor. */
@Entity
@jakarta.persistence.Table(uniqueConstraints = {
        @jakarta.persistence.UniqueConstraint(columnNames = {"professor_username", "scheduled_slot"}),
        @jakarta.persistence.UniqueConstraint(columnNames = {"presentation_room", "scheduled_slot"})
})
public class Project {

    @Id
    @GeneratedValue
    private Long id;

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

    private LocalDateTime createdAt;

    @Column(name = "professor_username")
    private String professorUsername;

    @Column(name = "scheduled_slot")
    private String scheduledSlot;

    @Column(name = "presentation_room")
    @Convert(converter = PresentationRoom.NumberConverter.class)
    private PresentationRoom presentationRoom;

    public PresentationRoom getPresentationRoom() {
        return presentationRoom;
    }

    public void assignPresentationRoom(PresentationRoom room) {
        presentationRoom = room;
    }

    public String getScheduledSlot() {
        return scheduledSlot;
    }

    public void schedulePresentation(String slot) {
        scheduledSlot = slot;
    }

    @ElementCollection
    @Column(name = "student_username", unique = true)
    private Set<String> memberUsernames = new java.util.HashSet<>();

    @ElementCollection
    private Set<String> presentationSlots = new java.util.HashSet<>();

    @ElementCollection
    private Set<String> offeredSlots = new java.util.HashSet<>();

    @com.fasterxml.jackson.annotation.JsonIgnore
    public Set<String> getOfferedSlots() {
        return offeredSlots;
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public Set<String> getMemberUsernames() {
        return java.util.Collections.unmodifiableSet(memberUsernames);
    }

    public void assignProfessor(String username) {
        professorUsername = username;
    }

    public void assignTeam(String professor, Set<String> members) {
        assignProfessor(professor);
        memberUsernames.addAll(members);
    }

    public void removeTeamMember(String username) {
        memberUsernames.remove(username);
    }

    public String getProfessorUsername() {
        return professorUsername;
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public Set<String> getPresentationSlots() {
        return presentationSlots;
    }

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
}