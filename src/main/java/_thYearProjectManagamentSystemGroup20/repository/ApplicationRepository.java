package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    //The project this student applied to, if any.
    Optional<Application> findByStudentUsername(String studentUsername);

    boolean existsByStudentUsername(String studentUsername);

    // How many students applied to a project, to check if it's full.
    long countByProject(Project project);

    // Spots taken on a project: rejected applications don't hold a spot
    long countByProjectAndStatusNot(Project project, ApplicationStatus status);

    List<Application> findByProject(Project project);

    List<Application> findByProjectAndStatusOrderByStudentUsername(Project project, ApplicationStatus status);

    List<Application> findByStatusAndProjectDemoProjectAndProjectStatusNot(
            ApplicationStatus status, boolean demoProject, ProjectStatus excludedStatus);

    List<Application> findByProjectDemoProjectTrueAndProjectStatusNotOrderByAppliedAtDesc(ProjectStatus projectStatus);

    // Applications to one professor's projects, newest first, leaving out projects with the given status
    List<Application> findByProjectOwnerUsernameAndProjectStatusNotOrderByAppliedAtDesc(
            String ownerUsername, ProjectStatus projectStatus);
}