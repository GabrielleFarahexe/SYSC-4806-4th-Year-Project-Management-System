package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/professor/applications")
public class ProfessorApplicationController {
    private final ApplicationService applications;

    public ProfessorApplicationController(ApplicationService applications) {
        this.applications = applications;
    }

    @GetMapping
    public String list(Authentication professor, Model model) {
        boolean admin = isAdmin(professor);
        model.addAttribute("applications", applications.getProfessorApplications(professor.getName(), admin));
        model.addAttribute("admin", admin);
        return "professor/applications";
    }

    private boolean isAdmin(Authentication user) {
        return AuthorityUtils.authorityListToSet(user.getAuthorities()).contains(Role.ADMIN.authority());
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, Authentication professor, RedirectAttributes redirect) {
        try {
            applications.approve(professor.getName(), isAdmin(professor), id);
            redirect.addFlashAttribute("success", "Application approved and student assigned.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("error", "This student already has a project assignment.");
        }
        return "redirect:/professor/applications";
    }
}
