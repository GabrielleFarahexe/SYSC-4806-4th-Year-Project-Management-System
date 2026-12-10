package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityService;
import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class PresentationService {
    private final ProjectRepository projects;
    private final ApplicationRepository applications;
    private final AvailabilityService availability;

    public PresentationService(ProjectRepository projects, ApplicationRepository applications,
                               AvailabilityService availability) {
        this.projects = projects;
        this.applications = applications;
        this.availability = availability;
    }

    public List<Project> availabilityProjects(String username, boolean professor, boolean demo) {
        if (professor) {
            return projects.findProjectsWithApplications(ApplicationStatus.ACCEPTED, ProjectStatus.DELETED)
                    .stream().filter(project -> project.isDemoProject() == demo && (demo || username.equals(project.getOwnerUsername())))
                    .toList();
        }
        return applications.findByStudentUsername(username)
                .filter(Application::isAccepted)
                .map(Application::getProject)
                .filter(project -> project.isDemoProject() == demo)
                .filter(project -> project.getStatus() != ProjectStatus.DELETED)
                .stream().toList();
    }

    public List<String> reservedSlots(Project project) {
        return projects.findReservedPresentationSlots(project.getOwnerUsername(), project.getId(), project.isDemoProject());
    }

    @Transactional
    public void saveAvailability(Long projectId, String username, boolean professor,
                                 boolean demo, List<String> slots) {
        Project project = lockProject(projectId);
        boolean participant = professor
                ? (demo || username.equals(project.getOwnerUsername())) && !acceptedStudents(project).isEmpty()
                : acceptedStudents(project).contains(username);
        if (!participant || project.isDemoProject() != demo || project.getPresentationSlot() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Availability is locked for this project.");
        }
        if (slots.stream().anyMatch(reservedSlots(project)::contains)) {
            throw new IllegalArgumentException("A selected slot is already booked for this professor.");
        }
        if (!professor) {
            List<String> offeredSlots = availability.getAvailability(project.getOwnerUsername(), project, true);
            if (offeredSlots.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Availability is locked for this project.");
            }
            if (!offeredSlots.containsAll(slots)) {
                throw new IllegalArgumentException("Choose only slots offered by the professor.");
            }
        }
        availability.saveAvailability(professor ? project.getOwnerUsername() : username, project, professor, slots);
    }

    public record SchedulingOption(Project project, List<String> students, List<String> commonSlots,
                                   String status) {}

    @Transactional(readOnly = true)
    public List<SchedulingOption> schedulingOptions(boolean demo) {
        return projects.findProjectsWithApplications(ApplicationStatus.ACCEPTED, ProjectStatus.DELETED)
                .stream().filter(project -> project.isDemoProject() == demo)
                .map(this::schedulingOption).filter(option -> !option.students().isEmpty()).toList();
    }

    private SchedulingOption schedulingOption(Project project) {
        List<String> reserved = reservedSlots(project);
        List<String> students = acceptedStudents(project);
        if (project.getPresentationSlot() != null) {
            return new SchedulingOption(project, students, List.of(), "Scheduled");
        }
        List<String> common = new ArrayList<>(availability.getAvailability(project.getOwnerUsername(), project, true));
        if (common.isEmpty()) {
            return new SchedulingOption(project, students, List.of(), "Waiting for professor availability");
        }
        for (String student : students) {
            List<String> slots = availability.getAvailability(student, project, false);
            if (slots.isEmpty()) {
                return new SchedulingOption(project, students, List.of(), "Waiting for student availability");
            }
            common.retainAll(slots);
        }
        if (common.isEmpty()) {
            return new SchedulingOption(project, students, List.of(), "No common slots");
        }
        common.removeAll(reserved);
        return new SchedulingOption(project, students, common,
                common.isEmpty() ? "Shared slots already booked" : "Ready to schedule");
    }

    @Transactional
    public void schedule(Long projectId, String slot, boolean demo) {
        Project project = lockProject(projectId);
        if (project.isDemoProject() != demo) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found.");
        }
        if (project.getPresentationSlot() != null) {
            throw new IllegalStateException("This project already has a scheduled presentation.");
        }
        if (reservedSlots(project).contains(slot)) {
            throw new IllegalStateException("The professor already has a presentation in that slot.");
        }
        SchedulingOption option = schedulingOption(project);
        if (option.students().isEmpty() || !option.commonSlots().contains(slot)) {
            throw new IllegalArgumentException("Choose a slot shared by the professor and all accepted students.");
        }

        project.assignPresentationSlot(slot);
    }

    private Project lockProject(Long projectId) {
        return projects.findByIdForUpdate(projectId)
                .filter(project -> project.getStatus() != ProjectStatus.DELETED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private List<String> acceptedStudents(Project project) {
        return applications.findByProjectAndStatusOrderByStudentUsername(project, ApplicationStatus.ACCEPTED)
                .stream().map(Application::getStudentUsername)
                .filter(username -> project.isDemoProject() || !Project.DEMO_OWNER.equals(username)).toList();
    }
}
