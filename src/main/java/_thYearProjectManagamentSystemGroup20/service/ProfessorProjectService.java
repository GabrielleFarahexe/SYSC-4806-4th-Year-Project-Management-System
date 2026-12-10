package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/*
 * Everything a professor can do to a project after creating it: edit it,
 * archive it, bring it back, or delete it.
 *
 * A project moves between three states:
 *
 *   ACTIVE  --archive-->  ARCHIVED  --restore-->  ACTIVE
 *   ACTIVE or ARCHIVED  --delete-->  DELETED (no way back)
 *
 * Every method takes the logged-in professor's username and checks it against
 * the project's owner, so one professor can never touch another's project,
 * even by typing a different id into the URL.
 */
@Service
public class ProfessorProjectService {

    private final ProjectRepository projectRepository;
    private final ApplicationService applicationService;

    public ProfessorProjectService(ProjectRepository projectRepository, ApplicationService applicationService) {
        this.projectRepository = projectRepository;
        this.applicationService = applicationService;
    }

    // The professor's projects in one state (one tab of the "My Projects" page), newest first
    public List<Project> getProjects(String ownerUsername, ProjectStatus status) {
        return projectRepository.findByOwnerUsernameAndDemoProjectAndStatusOrderByCreatedAtDesc(
                ownerUsername, Project.DEMO_OWNER.equals(ownerUsername), status);
    }

    // Looks up a project the professor is allowed to change. Every action below starts here.
    // If the project doesn't exist, belongs to someone else, or was deleted, we give the same
    // "not found" answer in all three cases, so we don't reveal other professors' projects.
    public Project getEditableProject(Long id, String ownerUsername) {
        return projectRepository.findById(id)
                .filter(p -> ownerUsername.equals(p.getOwnerUsername())
                        && p.isDemoProject() == Project.DEMO_OWNER.equals(ownerUsername))
                .filter(p -> p.getStatus() != ProjectStatus.DELETED)
                .orElseThrow(() -> new IllegalArgumentException("Project not found."));
    }

    // Saves the professor's edits.
    //
    // We load the real project from the database and copy over only the fields the edit
    // form shows. That way a tampered form can't change the id, the owner, the status
    // or the creation date.
    //
    // The team size can't drop below the number of students already holding a spot
    // (pending or accepted). Otherwise the project would end up with more students than
    // it allows. The controller shows this error next to the team size field.
    @Transactional
    public Project update(Long id, Project form, String ownerUsername) {
        Project project = getEditableProject(id, ownerUsername);

        int taken = applicationService.spotsTaken(project);
        if (form.getRequiredStudents() < taken) {
            throw new IllegalStateException(taken + " students already hold a spot, so at least "
                    + taken + " are required.");
        }

        project.setTitle(form.getTitle());
        project.setDescription(form.getDescription());
        project.setProgramRestrictions(form.getProgramRestrictions());
        project.setRequiredStudents(form.getRequiredStudents());
        return projectRepository.save(project);
    }

    // Takes a project off the student listing, so nobody new can apply.
    // Students who already applied keep their applications, and the professor
    // can still accept or reject them.
    @Transactional
    public Project archive(Long id, String ownerUsername) {
        return changeStatus(id, ownerUsername, ProjectStatus.ACTIVE, ProjectStatus.ARCHIVED);
    }

    // Undoes an archive: the project shows up for students again
    @Transactional
    public Project restore(Long id, String ownerUsername) {
        return changeStatus(id, ownerUsername, ProjectStatus.ARCHIVED, ProjectStatus.ACTIVE);
    }

    // Deletes a project for good, from the professor's point of view.
    //
    // This is a "soft" delete: the row stays in the database (handy for the coordinator's
    // records), but it's marked DELETED and hidden everywhere. Before that, every
    // application on it is rejected. Students who were accepted are marked unassigned again,
    // so they show up correctly in the coordinator's lists and can apply somewhere else.
    // Both steps run in one transaction, so if one fails, neither is saved.
    @Transactional
    public Project delete(Long id, String ownerUsername) {
        Project project = projectRepository.findByIdForUpdate(id)
                .filter(p -> ownerUsername.equals(p.getOwnerUsername())
                        && p.isDemoProject() == Project.DEMO_OWNER.equals(ownerUsername))
                .filter(p -> p.getStatus() != ProjectStatus.DELETED)
                .orElseThrow(() -> new IllegalArgumentException("Project not found."));
        applicationService.rejectAll(project);
        project.assignPresentationSlot(null);
        project.setStatus(ProjectStatus.DELETED);
        return projectRepository.save(project);
    }

    // Shared by archive and restore: moves the project from one state to the other, but only
    // if it's currently in the expected state. This catches double clicks and stale tabs
    // (e.g. archiving something already archived) and gives the professor a clear message
    // instead of quietly doing nothing.
    private Project changeStatus(Long id, String ownerUsername, ProjectStatus from, ProjectStatus to) {
        Project project = getEditableProject(id, ownerUsername);
        if (project.getStatus() != from) {
            throw new IllegalStateException("Project \"" + project.getTitle() + "\" is already "
                    + project.getStatus().name().toLowerCase() + ".");
        }
        project.setStatus(to);
        return projectRepository.save(project);
    }
}
