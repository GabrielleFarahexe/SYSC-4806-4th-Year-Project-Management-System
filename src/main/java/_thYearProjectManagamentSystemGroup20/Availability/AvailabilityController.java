package _thYearProjectManagamentSystemGroup20.Availability;

import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.service.PresentationService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping({"/availability", "/{role:student|professor}/availability"})
public class AvailabilityController {
    private final AvailabilityService availability;
    private final PresentationService presentations;

    public AvailabilityController(AvailabilityService availability, PresentationService presentations) {
        this.availability = availability;
        this.presentations = presentations;
    }

    @GetMapping
    public String showAvailability(@PathVariable(required = false) String role,
                                   @RequestParam(required = false) Long projectId,
                                   Model model, Authentication authentication) {
        String sidebarRole = resolveRole(role, authentication);
        boolean professor = sidebarRole.equals("professor");
        String username = authentication.getName();
        boolean demo = isAdmin(authentication);
        List<Project> projects = presentations.availabilityProjects(username, professor, demo);
        Project project = projectId == null ? projects.stream().findFirst().orElse(null)
                : projects.stream().filter(candidate -> projectId.equals(candidate.getId())).findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));

        List<String> offeredSlots = project == null || professor ? List.of()
                : availability.getAvailability(project.getOwnerUsername(), project, true);
        boolean enabled = project != null && project.getPresentationSlot() == null
                && (professor || !offeredSlots.isEmpty());

        model.addAttribute("role", sidebarRole);
        model.addAttribute("actingForProfessor", professor && demo);
        model.addAttribute("availabilityPath", availabilityPath(role));
        model.addAttribute("projects", projects);
        model.addAttribute("project", project);
        model.addAttribute("enabled", enabled);
        model.addAttribute("days", AvailabilityService.DAYS);
        model.addAttribute("hours", AvailabilityService.HOURS);
        List<String> reservedSlots = project == null ? List.of() : presentations.reservedSlots(project);
        if (professor && project != null && project.getPresentationSlot() != null) {
            reservedSlots = new ArrayList<>(reservedSlots);
            reservedSlots.add(project.getPresentationSlot());
        }
        model.addAttribute("reservedSlots", reservedSlots);
        model.addAttribute("selectedSlots", project == null ? List.of()
                : availability.getAvailability(professor ? project.getOwnerUsername() : username, project, professor));
        model.addAttribute("offeredSlots", offeredSlots);
        return "availability";
    }

    @PostMapping
    public String saveAvailability(@PathVariable(required = false) String role,
                                   @RequestParam Long projectId,
                                   @RequestParam(required = false) List<String> slots,
                                   Authentication authentication, RedirectAttributes redirectAttributes) {
        boolean professor = resolveRole(role, authentication).equals("professor");
        try {
            presentations.saveAvailability(projectId, authentication.getName(), professor, isAdmin(authentication),
                    slots == null ? List.of() : slots);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid availability slots", exception);
        }
        redirectAttributes.addFlashAttribute("success", "Availability saved successfully!");
        redirectAttributes.addAttribute("projectId", projectId);
        return "redirect:" + availabilityPath(role);
    }

    private boolean isAdmin(Authentication authentication) {
        return AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains("ROLE_ADMIN");
    }

    private String resolveRole(String role, Authentication authentication) {
        if (role != null) {
            return role;
        }
        return AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains("ROLE_PROFESSOR")
                ? "professor" : "student";
    }

    private String availabilityPath(String role) {
        return role == null ? "/availability" : "/" + role + "/availability";
    }
}
