package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ProjectRepository projectRepository;

    public ApplicationService(ApplicationRepository applicationRepository,
                              ProjectRepository projectRepository) {
        this.applicationRepository = applicationRepository;
        this.projectRepository = projectRepository;
    }

    // The project this student applied to, if any
    public Optional<Application> getApplication(String studentUsername) {
        return applicationRepository.findByStudentUsername(studentUsername);
    }

    // Spots still open on a project, never below 0
    public int spotsLeft(Project project) {
        long taken = applicationRepository.countByProject(project);
        return (int) Math.max(0, project.getRequiredStudents() - taken);
    }

    // Spots left for each project, keyed by project id
    public Map<Long, Integer> spotsLeft(List<Project> projects) {
        Map<Long, Integer> spots = new HashMap<>();
        for (Project project : projects) {
            spots.put(project.getId(), spotsLeft(project));
        }
        return spots;
    }

    // Applies a student to a project, or throws with a message if they can't
    @Transactional
    public Application apply(String studentUsername, Long projectId) {
        if (applicationRepository.existsByStudentUsername(studentUsername)) {
            throw new IllegalStateException("You have already applied to a project.");
        }

        Project project = projectRepository.findById(projectId)
                .filter(p -> p.getStatus() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("That project is not available."));

        if (spotsLeft(project) == 0) {
            throw new IllegalStateException("This project is full.");
        }

        return applicationRepository.save(new Application(studentUsername, project));
    }
}