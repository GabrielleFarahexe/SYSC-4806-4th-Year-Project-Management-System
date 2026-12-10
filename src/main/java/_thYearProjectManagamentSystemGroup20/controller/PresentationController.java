package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityService;
import _thYearProjectManagamentSystemGroup20.service.PresentationService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/coordinator/presentations")
public class PresentationController {
    private final PresentationService presentations;

    public PresentationController(PresentationService presentations) {
        this.presentations = presentations;
    }

    @GetMapping
    public String showSchedule(@RequestParam(required = false) Long projectId, Model model, Authentication authentication) {
        var options = presentations.schedulingOptions(isDemo(authentication));
        model.addAttribute("options", options);
        model.addAttribute("selection", options.stream()
                .filter(option -> option.project().getId().equals(projectId) && !option.commonSlots().isEmpty())
                .findFirst().orElse(null));
        model.addAttribute("days", AvailabilityService.DAYS);
        model.addAttribute("hours", AvailabilityService.HOURS);
        return "coordinator/presentations";
    }

    @PostMapping("/{projectId}")
    public String schedule(@PathVariable Long projectId,
                           @RequestParam String slot, RedirectAttributes redirect, Authentication authentication) {
        try {
            presentations.schedule(projectId, slot, isDemo(authentication));
            redirect.addFlashAttribute("success", "Presentation scheduled.");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
        } catch (DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("error", "This time is no longer available for the professor.");
        }
        return "redirect:/coordinator/presentations";
    }
    private boolean isDemo(Authentication authentication) {
        return AuthorityUtils.authorityListToSet(authentication.getAuthorities()).contains("ROLE_ADMIN");
    }
}
