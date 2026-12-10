package _thYearProjectManagamentSystemGroup20.Availability;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;

import _thYearProjectManagamentSystemGroup20.model.PresentationRoom;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AvailabilityService {

    private final ProjectRepository projects;

    public AvailabilityService(
            ProjectRepository projects) {
        this.projects = projects;
    }

    public List<String> reservedSlots(String professor) {
        return projects.reservedSlots(professor);
    }

    private List<String> available(Set<String> slots, String professor) {
        var reserved = reservedSlots(professor);
        return slots.stream().filter(slot -> !reserved.contains(slot)).toList();
    }

    public List<String> commonSlots(Project project) {
        return available(project.getPresentationSlots(), project.getProfessorUsername()).stream()
                .filter(project.getOfferedSlots()::contains).toList();
    }

    public List<String> schedulingSlots(Project project) {
        var reserved = reservedSlots(project.getProfessorUsername());
        return project.getPresentationSlots().stream()
                .filter(project.getOfferedSlots()::contains)
                .filter(slot -> slot.equals(project.getScheduledSlot()) || !reserved.contains(slot))
                .toList();
    }

    @Transactional
    public void schedule(Long projectId, String slot) {
        Project project = lockSchedulableProject(projectId);
        if (!schedulingSlots(project).contains(slot)) {
            throw new IllegalArgumentException("This time is no longer available for scheduling.");
        }
        project.schedulePresentation(slot);
    }

    @Transactional
    public void assignRoom(Long projectId, PresentationRoom room) {
        Project project = lockSchedulableProject(projectId);
        if (project.getScheduledSlot() == null) {
            throw new IllegalArgumentException("Schedule a time before assigning a room.");
        }
        project.assignPresentationRoom(room);
    }

    private Project lockSchedulableProject(Long projectId) {
        Project project = projects.lockProject(projectId).orElseThrow(() ->
                new IllegalArgumentException("Project no longer exists."));
        if (project.getStatus() != ProjectStatus.ACTIVE || project.getProfessorUsername() == null) {
            throw new IllegalArgumentException("An active project with a professor is required.");
        }
        if (project.getMemberUsernames().isEmpty()) {
            throw new IllegalArgumentException("Assign a student to this project before scheduling.");
        }
        return project;
    }

    @Transactional(readOnly = true)
    public List<String> allowedSlots(String student) {
        return projects.findByMemberUsernamesContaining(student)
                .map(project -> available(project.getOfferedSlots(), project.getProfessorUsername())).orElse(List.of());
    }

    @Transactional(readOnly = true)
    public List<String> teamSlots(String student) {
        return projects.findByMemberUsernamesContaining(student)
                .map(project -> commonSlots(project)).orElse(List.of());
    }

    @Transactional
    public void saveTeamSlots(String student, List<String> slots) {
        var project = projects.findByMemberUsernamesContaining(student)
                .orElseThrow(() -> new IllegalArgumentException("No project assigned"));
        project = projects.lockProject(project.getId()).orElseThrow();
        List<String> allowedSlots = available(project.getOfferedSlots(), project.getProfessorUsername());
        if (allowedSlots.isEmpty() || !allowedSlots.containsAll(slots)) {
            throw new IllegalArgumentException("Professor is unavailable");
        }
        project.getPresentationSlots().clear();
        project.getPresentationSlots().addAll(slots);
    }

    public List<Project> professorProjects(String username) {
        return projects.findByProfessorUsernameOrderByIdAsc(username).stream()
                .filter(project -> project.getStatus() != ProjectStatus.DELETED)
                .toList();
    }

    public List<Project> adminProjects() {
        return projects.findByStatusNotOrderByTitleAsc(ProjectStatus.DELETED).stream()
                .filter(project -> project.getProfessorUsername() != null)
                .toList();
    }

    public String projectProfessorForAdmin(Long projectId) {
        return projects.findById(projectId)
                .filter(project -> project.getStatus() != ProjectStatus.DELETED)
                .map(Project::getProfessorUsername)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Project not found"));
    }

    private Project ownedProject(String username, Long id) {
        return projects.findByIdAndProfessorUsername(id, username)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Project not found"));
    }

    @Transactional(readOnly = true)
    public List<String> getAvailability(String username, Long projectId) {
        return available(ownedProject(username, projectId).getOfferedSlots(), username);
    }

    @Transactional(readOnly = true)
    public Set<String> slotsOfferedToOtherProjects(String username, Long projectId) {
        Project project = ownedProject(username, projectId);
        return slotsOfferedToOtherProjects(project, professorProjects(username));
    }

    private Set<String> slotsOfferedToOtherProjects(Project project, List<Project> professorProjects) {
        Set<String> taken = new HashSet<>();
        for (Project other : professorProjects) {
            if (!other.getId().equals(project.getId())) {
                taken.addAll(other.getOfferedSlots());
            }
        }
        // Existing offers can be kept or removed even if older data contains overlaps.
        taken.removeAll(project.getOfferedSlots());
        return taken;
    }

    @Transactional
    public void saveAvailability(String username, Long projectId, List<String> slots) {
        List<Project> professorProjects = projects.lockProfessorProjects(username, ProjectStatus.DELETED);
        Project project = professorProjects.stream()
                .filter(candidate -> projectId.equals(candidate.getId()))
                .findFirst()
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Project not found"));
        var reserved = reservedSlots(username);
        if (!Collections.disjoint(reserved, slots)) {
            throw new IllegalArgumentException("Time already scheduled");
        }
        for (String slot : slots) {
            String[] parts = slot == null ? new String[0] : slot.split("_", -1);
            if (parts.length != 2 || !parts[1].matches("9|1[0-5]")) {
                throw new IllegalArgumentException("Invalid availability slot");
            }
            Weekday.valueOf(parts[0]);
        }
        if (!Collections.disjoint(slotsOfferedToOtherProjects(project, professorProjects), slots)) {
            throw new IllegalArgumentException("Time already offered to another project");
        }
        Set<String> updated = new HashSet<>(project.getOfferedSlots());
        updated.retainAll(reserved);
        updated.addAll(slots);
        project.getOfferedSlots().clear();
        project.getOfferedSlots().addAll(updated);
        project.getPresentationSlots().retainAll(updated);
    }
}
