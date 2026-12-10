package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.model.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import jakarta.validation.Valid;

import java.security.Principal;

/**
 * Professor portal: dashboard and "Add Project" form.
 * (Manage Projects, Applications and Availability pages can be added
 * to this controller or to their own controllers under /professor.)
 */
@Controller
@RequestMapping("/professor")
public class ProfessorController {

    private final ProjectRepository projectRepository;

    private final ApplicationService applications;

    public ProfessorController(ProjectRepository projectRepository, ApplicationService applications) {
        this.projectRepository = projectRepository;
        this.applications = applications;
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
    public String dashboard(Model model, Authentication user) {
        model.addAttribute("totalProjects", projectRepository.countByStatusNot(ProjectStatus.DELETED));
        model.addAttribute("activeProjects", projectRepository.countByStatus(ProjectStatus.ACTIVE));
        model.addAttribute("totalApplications", applications.countPendingApplications(user.getName(), isAdmin(user)));
        model.addAttribute("upcomingPresentations", projectRepository.countScheduledPresentations(
                ProjectStatus.ACTIVE, user.getName(), isAdmin(user)));
        model.addAttribute("recentProjects",
                projectRepository.findTop5ByStatusNotOrderByCreatedAtDesc(ProjectStatus.DELETED));
        return "professor/dashboard";
    }

    // -===== Add Project =======

    @GetMapping("/projects")
    public String projects(Authentication user, Model model) {
        boolean admin = isAdmin(user);
        var projects = admin ? projectRepository.findByStatusNotOrderByTitleAsc(ProjectStatus.DELETED)
                : projectRepository.findByProfessorUsernameAndStatusNotOrderByTitleAsc(
                        user.getName(), ProjectStatus.DELETED);
        model.addAttribute("projects", projects);
        model.addAttribute("admin", admin);
        return "professor/projects";
    }

    private boolean isAdmin(Authentication user) {
        return AuthorityUtils.authorityListToSet(user.getAuthorities()).contains(Role.ADMIN.authority());
    }

    @GetMapping("/projects/new")
    public String newProjectForm(Model model) {
        model.addAttribute("project", new Project());
        return "professor/project-form";
    }

    @PostMapping("/projects")
    public String createProject(@Valid @ModelAttribute("project") Project project,
            BindingResult bindingResult,
            Principal professor,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "professor/project-form"; // re-show the form with error messages
        }
        // Never trust these from the form
        project.setId(null);
        project.setStatus(ProjectStatus.ACTIVE);
        project.setCreatedAt(null);

        project.assignProfessor(professor.getName());
        Project saved = projectRepository.save(project);
        redirectAttributes.addFlashAttribute("successMessage",
                "Project \"" + saved.getTitle() + "\" was created.");
        return "redirect:/professor";
    }
}