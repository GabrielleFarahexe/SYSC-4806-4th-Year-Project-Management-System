package _thYearProjectManagamentSystemGroup20.Availability;

import _thYearProjectManagamentSystemGroup20.model.Role;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.IntStream;

@Controller
@RequestMapping({"/availability", "/{role:student|professor}/availability"})
public class AvailabilityController {

    private final AvailabilityService service;

    public AvailabilityController(AvailabilityService service) {
        this.service = service;
    }

    @GetMapping
    public String showAvailability(
            @PathVariable(name = "role", required = false) String role,
            @RequestParam(required = false) Long projectId,
            Model model,
            Authentication authentication) {

        String username = authentication.getName();

        String sidebarRole = role;
        if (sidebarRole == null) {
            sidebarRole = AuthorityUtils.authorityListToSet(authentication.getAuthorities())
                    .contains(Role.PROFESSOR.authority()) ? "professor" : "student";
        }
        model.addAttribute("role", sidebarRole);
        model.addAttribute("availabilityPath", availabilityPath(role));

        model.addAttribute("days", List.of(Weekday.values()));

        model.addAttribute("hours",
                IntStream.range(9, 16).boxed().toList());

        if (sidebarRole.equals("student")) {
            model.addAttribute("selectedSlots", service.teamSlots(username));
            model.addAttribute("allowedSlots", service.allowedSlots(username));
        } else {
            boolean admin = isAdmin(authentication);
            var projects = admin ? service.adminProjects() : service.professorProjects(username);
            if (projectId == null && !projects.isEmpty()) projectId = projects.get(0).getId();
            model.addAttribute("projects", projects);
            model.addAttribute("projectId", projectId);
            model.addAttribute("admin", admin);
            String professor = admin && projectId != null ? service.projectProfessorForAdmin(projectId) : username;
            model.addAttribute("reserved", service.reservedSlots(professor));
            model.addAttribute("selectedSlots", projectId == null ? List.of() : service.getAvailability(professor, projectId));
            if (projectId != null) {
                model.addAttribute("offeredElsewhere", service.slotsOfferedToOtherProjects(professor, projectId));
            }
        }

        return "availability";
    }

    @PostMapping
    public String saveAvailability(
            @PathVariable(name = "role", required = false) String role,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long nextProjectId,
            @RequestParam(name = "slots", required = false)
            List<String> slots,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        String username = authentication.getName();

        try {
            boolean professor = role == null ? AuthorityUtils.authorityListToSet(authentication.getAuthorities())
                    .contains(Role.PROFESSOR.authority()) : role.equals("professor");
            List<String> selection = slots == null ? List.of() : slots;
            if (professor) {
                if (projectId == null) throw new IllegalArgumentException("Choose a project");
                String owner = isAdmin(authentication) ? service.projectProfessorForAdmin(projectId) : username;
                service.saveAvailability(owner, projectId, selection);
                redirectAttributes.addAttribute("projectId", nextProjectId == null ? projectId : nextProjectId);
            }
            else service.saveTeamSlots(username, selection);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid availability slots", exception);
        }

        redirectAttributes.addFlashAttribute(
                "success",
                "Availability saved successfully!"
        );

        return "redirect:" + availabilityPath(role);
    }

    private boolean isAdmin(Authentication authentication) {
        return AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains(Role.ADMIN.authority());
    }

    private String availabilityPath(String role) {
        return role == null ? "/availability" : "/" + role + "/availability";
    }
}
