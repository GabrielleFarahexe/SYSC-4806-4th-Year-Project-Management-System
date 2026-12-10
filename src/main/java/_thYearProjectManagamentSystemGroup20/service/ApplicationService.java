package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ProjectRepository projectRepository;
    private final AppUserRepository appUserRepository;
    private final StudentRepository studentRepository;

    public ApplicationService(ApplicationRepository applicationRepository,
                              ProjectRepository projectRepository,
                              AppUserRepository appUserRepository,
                              StudentRepository studentRepository) {
        this.applicationRepository = applicationRepository;
        this.projectRepository = projectRepository;
        this.appUserRepository = appUserRepository;
        this.studentRepository = studentRepository;
    }

    // The project this student applied to, if any
    public Optional<Application> getApplication(String studentUsername) {
        return applicationRepository.findByStudentUsername(studentUsername);
    }

    // Spots taken on a project. Rejected applications free their spot.
    public int spotsTaken(Project project) {
        return (int) applicationRepository.countByProjectAndStatusNot(project, ApplicationStatus.REJECTED);
    }

    // Spots still open on a project, never below 0
    public int spotsLeft(Project project) {
        return Math.max(0, project.getRequiredStudents() - spotsTaken(project));
    }

    // Spots left for each project, keyed by project id
    public Map<Long, Integer> spotsLeft(List<Project> projects) {
        Map<Long, Integer> spots = new HashMap<>();
        for (Project project : projects) {
            spots.put(project.getId(), spotsLeft(project));
        }
        return spots;
    }

    // Applies a student to a project, or throws with a message if they can't.
    // A student whose application was rejected may apply to a different project.
    @Transactional
    public Application apply(String studentUsername, Long projectId, boolean demo) {
        Optional<Application> existing = applicationRepository.findByStudentUsername(studentUsername);
        if (existing.isPresent() && existing.get().getProject().isDemoProject() == demo
                && !existing.get().isRejected()) {
            throw new IllegalStateException("You have already applied to a project.");
        }

        Project project = projectRepository.findById(projectId)
                .filter(p -> p.getStatus() == ProjectStatus.ACTIVE && p.isDemoProject() == demo)
                .orElseThrow(() -> new IllegalArgumentException("That project is not available."));

        if (existing.isPresent() && existing.get().getProject().getId().equals(project.getId())) {
            throw new IllegalStateException("Your application to this project was not accepted.");
        }

        if (spotsLeft(project) == 0) {
            throw new IllegalStateException("This project is full.");
        }

        // One application per student: replace the rejected one
        if (existing.isPresent()) {
            applicationRepository.delete(existing.get());
            applicationRepository.flush();
        }
        return applicationRepository.save(new Application(studentUsername, project));
    }

    @Transactional
    public void separateLegacyDemoApplication() {
        for (Project project : projectRepository.findByOwnerUsernameAndDemoProjectFalse(Project.DEMO_OWNER)) {
            if (applicationRepository.findByProject(project).stream()
                    .allMatch(application -> Project.DEMO_OWNER.equals(application.getStudentUsername()))) {
                project.markAsDemoProject();
            }
        }

        applicationRepository.findByStudentUsername(Project.DEMO_OWNER)
                .filter(application -> !application.getProject().isDemoProject())
                .ifPresent(application -> {
                    Project original = projectRepository.findByIdForUpdate(application.getProject().getId())
                            .orElseThrow();
                    Project demo = new Project("Demo Presentation Project",
                            "Practice applying and scheduling a presentation with the demo account.", Set.of(), 1);
                    demo.setOwnerUsername(Project.DEMO_OWNER);
                    demo.markAsDemoProject();
                    projectRepository.save(demo);

                    String slot = original.getPresentationSlot();
                    if (slot != null && application.isAccepted() && applicationRepository
                            .findByProjectAndStatusOrderByStudentUsername(original, ApplicationStatus.ACCEPTED)
                            .stream().allMatch(candidate -> Project.DEMO_OWNER.equals(candidate.getStudentUsername()))) {
                        original.assignPresentationSlot(null);
                        if (!projectRepository.findReservedPresentationSlots(Project.DEMO_OWNER, demo.getId(), true).contains(slot)) {
                            demo.assignPresentationSlot(slot);
                        }
                    }
                    application.moveToDemoProject(demo);
                });
    }

    // ----- Professor side -----

    public List<Application> getApplicationsForAdmin() {
        return applicationRepository.findByProjectDemoProjectTrueAndProjectStatusNotOrderByAppliedAtDesc(ProjectStatus.DELETED);
    }

    // Applications to a professor's projects that are not deleted, newest first
    public List<Application> getApplicationsForProfessor(String professorUsername) {
        return applicationRepository.findByProjectOwnerUsernameAndProjectStatusNotOrderByAppliedAtDesc(
                professorUsername, ProjectStatus.DELETED).stream()
                .filter(application -> !application.getProject().isDemoProject()
                        && !Project.DEMO_OWNER.equals(application.getStudentUsername()))
                .toList();
    }

    @Transactional
    public Application accept(Long applicationId, String professorUsername, boolean admin) {
        Application application = getPendingApplication(applicationId, professorUsername, admin);
        if (application.getProject().getPresentationSlot() != null) {
            throw new IllegalStateException("A presentation has already been scheduled for this project.");
        }
        application.setStatus(ApplicationStatus.ACCEPTED);
        if (!application.getProject().isDemoProject()) {
            setStudentAssigned(application.getStudentUsername(), true);
        }
        return applicationRepository.save(application);
    }

    @Transactional
    public Application reject(Long applicationId, String professorUsername, boolean admin) {
        Application application = getPendingApplication(applicationId, professorUsername, admin);
        application.setStatus(ApplicationStatus.REJECTED);
        return applicationRepository.save(application);
    }

    // Used when a project is deleted: every student on it is released
    @Transactional
    public void rejectAll(Project project) {
        for (Application application : applicationRepository.findByProject(project)) {
            if (application.isAccepted() && !project.isDemoProject()) {
                setStudentAssigned(application.getStudentUsername(), false);
            }
            application.setStatus(ApplicationStatus.REJECTED);
            applicationRepository.save(application);
        }
    }

    private Application getPendingApplication(Long applicationId, String professorUsername, boolean admin) {
        // Serialize decisions with each other and with presentation booking and project deletion.
        projectRepository.findByApplicationIdForUpdate(applicationId)
                .filter(project -> project.isDemoProject() == admin)
                .filter(project -> admin || professorUsername.equals(project.getOwnerUsername()))
                .filter(project -> project.getStatus() != ProjectStatus.DELETED)
                .orElseThrow(() -> new IllegalArgumentException("Application not found."));
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found."));
        if (!application.isPending()) {
            throw new IllegalStateException("This application was already "
                    + application.getStatus().name().toLowerCase() + ".");
        }
        return application;
    }

    // Keeps the coordinator's assigned / unassigned student lists in sync
    private void setStudentAssigned(String studentUsername, boolean assigned) {
        appUserRepository.findByUsername(studentUsername)
                .map(AppUser::getStudentNumber)
                .filter(Objects::nonNull)
                .flatMap(studentRepository::findByStudentNumber)
                .ifPresent(student -> {
                    student.setAssigned(assigned);
                    studentRepository.save(student);
                });
    }
}
