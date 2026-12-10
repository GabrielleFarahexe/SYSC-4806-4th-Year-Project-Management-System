package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends CrudRepository<Project, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id")
    Optional<Project> findByIdForUpdate(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = (select a.project.id from Application a where a.id = :applicationId)")
    Optional<Project> findByApplicationIdForUpdate(Long applicationId);

    @Query("""
            select p from Project p
            where p.status <> :excludedStatus and exists (
                select 1 from Application a where a.project = p and a.status = :status
            )
            order by p.title, p.id
            """)
    List<Project> findProjectsWithApplications(ApplicationStatus status, ProjectStatus excludedStatus);

    @Query("""
            select p.presentationSlot from Project p
            where p.ownerUsername = :username and p.id <> :projectId
                and p.demoProject = :demoProject and p.presentationSlot is not null
            """)
    List<String> findReservedPresentationSlots(String username, Long projectId, boolean demoProject);

    long countByDemoProjectAndPresentationSlotIsNotNull(boolean demoProject);

    long countByDemoProjectAndStatus(boolean demoProject, ProjectStatus status);

    long countByOwnerUsernameAndDemoProjectAndPresentationSlotIsNotNull(String ownerUsername, boolean demoProject);

    /** Total projects, ignoring deleted ones. */
    long countByStatusNot(ProjectStatus status);

    long countByStatus(ProjectStatus status);

    /** Newest projects first, for the dashboard's Recent Activity feed. */
    List<Project> findTop5ByStatusNotOrderByCreatedAtDesc(ProjectStatus status);

    /** Active projects in alphabetical order, for the student pages. */
    List<Project> findByStatusOrderByTitleAsc(ProjectStatus status);

    // ----- One professor's projects -----

    long countByOwnerUsernameAndDemoProjectAndStatusNot(String ownerUsername, boolean demoProject, ProjectStatus status);

    long countByOwnerUsernameAndDemoProjectAndStatus(String ownerUsername, boolean demoProject, ProjectStatus status);

    List<Project> findTop5ByOwnerUsernameAndDemoProjectAndStatusNotOrderByCreatedAtDesc(
            String ownerUsername, boolean demoProject, ProjectStatus status);

    /** One tab (Active / Archived / Deleted) of the Manage Projects page. */
    List<Project> findByOwnerUsernameAndDemoProjectAndStatusOrderByCreatedAtDesc(
            String ownerUsername, boolean demoProject, ProjectStatus status);

    List<Project> findByOwnerUsernameAndDemoProjectFalse(String ownerUsername);

    /** Projects created before projects had an owner. */
    List<Project> findByOwnerUsernameIsNull();
}