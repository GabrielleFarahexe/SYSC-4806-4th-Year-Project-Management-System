package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface ProjectRepository extends CrudRepository<Project, Long> {

    /** Total projects, ignoring deleted ones. */
    long countByStatusNot(ProjectStatus status);

    long countByStatus(ProjectStatus status);

    /** Newest projects first, for the dashboard's Recent Activity feed. */
    List<Project> findTop5ByStatusNotOrderByCreatedAtDesc(ProjectStatus status);

    /** Active projects in alphabetical order, for the student pages. */
    List<Project> findByStatusOrderByTitleAsc(ProjectStatus status);

    // ----- One professor's projects -----

    long countByOwnerUsernameAndStatusNot(String ownerUsername, ProjectStatus status);

    long countByOwnerUsernameAndStatus(String ownerUsername, ProjectStatus status);

    List<Project> findTop5ByOwnerUsernameAndStatusNotOrderByCreatedAtDesc(String ownerUsername, ProjectStatus status);

    /** One tab (Active / Archived / Deleted) of the Manage Projects page. */
    List<Project> findByOwnerUsernameAndStatusOrderByCreatedAtDesc(String ownerUsername, ProjectStatus status);

    /** Projects created before projects had an owner. */
    List<Project> findByOwnerUsernameIsNull();
}