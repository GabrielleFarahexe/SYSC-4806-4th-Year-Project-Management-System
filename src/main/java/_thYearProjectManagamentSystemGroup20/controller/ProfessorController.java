package _thYearProjectManagamentSystemGroup20.controller;

import java.util.List;
import java.util.function.Supplier;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import _thYearProjectManagamentSystemGroup20.service.ProfessorProjectService;
import jakarta.validation.Valid;

/**
 * Professor portal: dashboard, add / edit / archive / delete projects, and
 * accept or reject student applications. A professor only sees and changes
 * the projects they created. The admin account works with demo projects.
 */
@Controller
@RequestMapping("/professor")
public class ProfessorController {

    private final ProjectRepository projectRepository;
    private final ProfessorProjectService professorProjectService;
    private final ApplicationService applicationService;

    public ProfessorController(ProjectRepository projectRepository,
            ProfessorProjectService professorProjectService,
            ApplicationService applicationService) {
        this.projectRepository = projectRepository;
        this.professorProjectService = professorProjectService;
        this.applicationService = applicationService;
    }

    /**
     * Program list for the restrictions dropdown, available to every view of this
     * controller.
     */
    @ModelAttribute("programs")
    public Program[] programs() {
        return Program.values();
    }

    // ====== DASHBOARD =======

    @GetMapping
    public String dashboard(Model model, Authentication authentication) {
        String me = authentication.getName();
        boolean admin = isAdmin(authentication);
        List<Application> applications = applicationsFor(authentication, admin);
        model.addAttribute("admin", admin);

        model.addAttribute("totalProjects", projectRepository.countByOwnerUsernameAndDemoProjectAndStatusNot(me, admin, ProjectStatus.DELETED));
        model.addAttribute("activeProjects", projectRepository.countByOwnerUsernameAndDemoProjectAndStatus(me, admin, ProjectStatus.ACTIVE));
        model.addAttribute("totalApplications", (long) applications.size());
        model.addAttribute("pendingApplications", applications.stream().filter(Application::isPending).toList());
        model.addAttribute("upcomingPresentations",
                projectRepository.countByOwnerUsernameAndDemoProjectAndPresentationSlotIsNotNull(me, admin));
        model.addAttribute("recentProjects",
                projectRepository.findTop5ByOwnerUsernameAndDemoProjectAndStatusNotOrderByCreatedAtDesc(me, admin, ProjectStatus.DELETED));
        return "professor/dashboard";
    }

    // -===== Add Project =======

    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("project", new Project());
        return "professor/project-form";
    }

    @PostMapping("/projects")
    public String createProject(@Valid @ModelAttribute("project") Project project,
            BindingResult bindingResult,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "professor/project-form"; // re-show the form with error messages
        }
        // Never trust these from the form
        project.setId(null);
        project.setStatus(ProjectStatus.ACTIVE);
        project.setCreatedAt(null);
        project.setOwnerUsername(authentication.getName());
        if (isAdmin(authentication)) {
            project.markAsDemoProject();
        }

        Project saved = projectRepository.save(project);
        redirectAttributes.addFlashAttribute("successMessage",
                "Project \"" + saved.getTitle() + "\" was created.");
        return "redirect:/professor";
    }

    // ====== Manage Projects =======

    @GetMapping("/projects")
    public String projects(@RequestParam(defaultValue = "ACTIVE") ProjectStatus status,
            Model model, Authentication authentication) {
        List<Project> projects = professorProjectService.getProjects(authentication.getName(), status);
        model.addAttribute("projects", projects);
        model.addAttribute("status", status);
        model.addAttribute("statuses", ProjectStatus.values());
        model.addAttribute("spotsLeft", applicationService.spotsLeft(projects));
        return "professor/projects";
    }

    @GetMapping("/projects/{id}/edit")
    public String editProjectForm(@PathVariable Long id, Model model, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("project", professorProjectService.getEditableProject(id, authentication.getName()));
            return "professor/project-form";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/professor/projects";
        }
    }

    @PostMapping("/projects/{id}")
    public String updateProject(@PathVariable Long id,
            @Valid @ModelAttribute("project") Project project,
            BindingResult bindingResult,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        project.setId(id); // the form posts to /projects/{id}; keep it so a re-shown form posts back here
        if (bindingResult.hasErrors()) {
            return "professor/project-form";
        }
        try {
            Project saved = professorProjectService.update(id, project, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Project \"" + saved.getTitle() + "\" was updated.");
            return "redirect:/professor/projects?status=" + saved.getStatus();
        } catch (IllegalStateException e) {
            bindingResult.rejectValue("requiredStudents", "tooFew", e.getMessage());
            return "professor/project-form";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/professor/projects";
        }
    }

    @PostMapping("/projects/{id}/archive")
    public String archiveProject(@PathVariable Long id, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        return projectAction(() -> professorProjectService.archive(id, authentication.getName()),
                "archived", ProjectStatus.ACTIVE, redirectAttributes);
    }

    @PostMapping("/projects/{id}/restore")
    public String restoreProject(@PathVariable Long id, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        return projectAction(() -> professorProjectService.restore(id, authentication.getName()),
                "restored", ProjectStatus.ARCHIVED, redirectAttributes);
    }

    @PostMapping("/projects/{id}/delete")
    public String deleteProject(@PathVariable Long id,
            @RequestParam(defaultValue = "ACTIVE") ProjectStatus from,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        return projectAction(() -> professorProjectService.delete(id, authentication.getName()),
                "deleted", from, redirectAttributes);
    }

    // Runs an archive / restore / delete, then goes back to the tab it was clicked on
    private String projectAction(Supplier<Project> action, String verb,
            ProjectStatus backTo, RedirectAttributes redirectAttributes) {
        try {
            Project project = action.get();
            redirectAttributes.addFlashAttribute("successMessage",
                    "Project \"" + project.getTitle() + "\" was " + verb + ".");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/professor/projects?status=" + backTo;
    }

    // ====== Applications =======

    @GetMapping("/applications")
    public String applications(Model model, Authentication authentication) {
        boolean admin = isAdmin(authentication);
        model.addAttribute("admin", admin);
        model.addAttribute("applications", applicationsFor(authentication, admin));
        return "professor/applications";
    }

    @PostMapping("/applications/{id}/accept")
    public String acceptApplication(@PathVariable Long id,
            @RequestParam(required = false) String from,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            Application application = applicationService.accept(id, authentication.getName(), isAdmin(authentication));
            redirectAttributes.addFlashAttribute("successMessage",
                    application.getStudentUsername() + " was accepted to " + application.getProject().getTitle() + ".");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return applicationsRedirect(from);
    }

    @PostMapping("/applications/{id}/reject")
    public String rejectApplication(@PathVariable Long id,
            @RequestParam(required = false) String from,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            Application application = applicationService.reject(id, authentication.getName(), isAdmin(authentication));
            redirectAttributes.addFlashAttribute("successMessage",
                    application.getStudentUsername() + " was rejected from " + application.getProject().getTitle() + ".");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return applicationsRedirect(from);
    }

    private boolean isAdmin(Authentication authentication) {
        return AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains("ROLE_ADMIN");
    }

    private List<Application> applicationsFor(Authentication authentication, boolean admin) {
        return admin ? applicationService.getApplicationsForAdmin()
                : applicationService.getApplicationsForProfessor(authentication.getName());
    }

    // Only two fixed targets, so the parameter can't redirect anywhere else
    private String applicationsRedirect(String from) {
        return "dashboard".equals(from) ? "redirect:/professor" : "redirect:/professor/applications";
    }
}
