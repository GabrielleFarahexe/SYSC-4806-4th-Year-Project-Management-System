package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import _thYearProjectManagamentSystemGroup20.service.ProjectService;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class StudentProjectController {

    private final ProjectService projectService;
    private final ApplicationService applicationService;

    public StudentProjectController(ProjectService projectService, ApplicationService applicationService) {
        this.projectService = projectService;
        this.applicationService = applicationService;
    }

    @GetMapping("/student/dashboard")
    public String viewDashboard(Model model, Authentication authentication) {

        List<Project> projects = projectService.getActiveProjects(isDemo(authentication));

        int totalSpots = 0;
        for (Project project : projects) {
            totalSpots += project.getRequiredStudents();
        }

        model.addAttribute("totalProjects", projects.size());
        model.addAttribute("totalPrograms", projectService.getProgramsInUse(isDemo(authentication)).size());
        model.addAttribute("totalSpots", totalSpots);
        model.addAttribute("featuredProjects", projects.subList(0, Math.min(3, projects.size())));
        model.addAttribute("myApplication", applicationService.getApplication(authentication.getName())
                .filter(application -> application.getProject().isDemoProject() == isDemo(authentication)).orElse(null));

        return "student/dashboard";
    }

    @GetMapping("/student/projects")
    public String viewProjects(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String program,
            Model model, Authentication authentication) {

        List<Project> projects = projectService.searchProjects(keyword, program, isDemo(authentication));

        model.addAttribute("projects", projects);
        model.addAttribute("programs", Program.values());
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedProgram", program);
        model.addAttribute("spotsLeft", applicationService.spotsLeft(projects));
        model.addAttribute("myApplication", applicationService.getApplication(authentication.getName())
                .filter(application -> application.getProject().isDemoProject() == isDemo(authentication)).orElse(null));

        return "student/projects";
    }

    // Apply button on Browse Projects, then back to the page with a message
    @PostMapping("/student/projects/{id}/apply")
    public String apply(@PathVariable Long id, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            Application application = applicationService.apply(authentication.getName(), id, isDemo(authentication));
            redirectAttributes.addFlashAttribute("success",
                    "You applied to " + application.getProject().getTitle() + ".");
        } catch (IllegalStateException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/student/projects";
    }
    private boolean isDemo(Authentication authentication) {
        return AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains("ROLE_ADMIN");
    }
}
