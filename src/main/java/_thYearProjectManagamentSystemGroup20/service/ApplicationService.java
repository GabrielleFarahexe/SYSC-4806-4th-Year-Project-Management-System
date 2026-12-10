package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Application;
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
import java.util.Optional;
import java.util.Set;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ProjectRepository projectRepository;
    private final AppUserRepository users;
    private final StudentRepository students;

    public ApplicationService(ApplicationRepository applicationRepository,
                              ProjectRepository projectRepository, AppUserRepository users,
                              StudentRepository students) {
        this.applicationRepository = applicationRepository;
        this.projectRepository = projectRepository;
        this.users = users;
        this.students = students;
    }

    public List<Application> getApplications(String studentUsername) {
        return applicationRepository.findByStudentUsernameOrderByAppliedAtDesc(studentUsername);
    }

    public List<Application> getProfessorApplications(String professor, boolean admin) {
        return admin ? applicationRepository.findAllByOrderByAppliedAtDesc()
                : applicationRepository.findByProjectProfessorUsernameOrderByAppliedAtDesc(professor);
    }

    public long countPendingApplications(String professor, boolean admin) {
        return applicationRepository.countPending(admin ? null : professor, Application.Status.PENDING);
    }

    public int spotsLeft(Project project) {
        return Math.max(0, project.getRequiredStudents() - project.getMemberUsernames().size());
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> spotsLeft(List<Project> projects) {
        Map<Long, Integer> spots = new HashMap<>();
        for (Project project : projects) {
            spots.put(project.getId(), spotsLeft(project));
        }
        return spots;
    }

    @Transactional
    public Application apply(String studentUsername, Long projectId) {
        users.lockByUsername(studentUsername);
        requireUnassigned(studentUsername);
        if (applicationRepository.existsByStudentUsernameAndProjectId(studentUsername, projectId)) {
            throw new IllegalStateException("You have already applied to this project.");
        }

        Project project = lockActiveProject(projectId);
        requireSpace(project);
        return applicationRepository.save(new Application(studentUsername, project));
    }

    @Transactional
    public void approve(String professor, boolean admin, Long applicationId) {
        Application requested = applicationRepository.findById(applicationId)
                .filter(application -> admin || professor.equals(application.getProject().getProfessorUsername()))
                .orElseThrow(() -> new IllegalArgumentException("Application not found."));
        String student = requested.getStudentUsername();
        Optional<AppUser> account = users.lockByUsername(student);
        requireUnassigned(student);

        Project project = lockActiveProject(requested.getProject().getId());
        requireSpace(project);
        List<Application> applications = getApplications(student);
        Application pending = applications.stream()
                .filter(application -> application.getId().equals(applicationId))
                .filter(Application::isPending)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("This application is no longer pending."));
        pending.approve();
        applications.stream()
                .filter(Application::isPending)
                .forEach(Application::close);
        project.assignTeam(project.getProfessorUsername(), Set.of(student));
        account.map(AppUser::getStudentNumber)
                .flatMap(students::findByStudentNumber)
                .ifPresent(record -> record.setAssigned(true));
    }

    private Project lockActiveProject(Long projectId) {
        return projectRepository.lockProject(projectId)
                .filter(project -> project.getStatus() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("That project is not available."));
    }

    private void requireUnassigned(String student) {
        if (projectRepository.findByMemberUsernamesContaining(student).isPresent()) {
            throw new IllegalStateException("You are already assigned to a project.");
        }
    }

    private void requireSpace(Project project) {
        if (spotsLeft(project) == 0) {
            throw new IllegalStateException("This project is full.");
        }
    }
}
