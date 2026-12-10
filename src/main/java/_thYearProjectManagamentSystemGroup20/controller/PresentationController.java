package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityService;
import _thYearProjectManagamentSystemGroup20.model.PresentationRoom;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import _thYearProjectManagamentSystemGroup20.Availability.Weekday;
import java.util.List;
import java.util.HashMap;
import java.util.stream.IntStream;

@Controller
@RequestMapping("/coordinator/presentations")
public class PresentationController {
    private final ProjectRepository projects;
    private final AvailabilityService availability;

    public PresentationController(ProjectRepository projects, AvailabilityService availability) {
        this.projects = projects;
        this.availability = availability;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String list(@RequestParam(required = false) Integer room, Model model) {
        var assigned = projects.findAssignedProjects(ProjectStatus.ACTIVE).stream()
                .filter(project -> room == null || (project.getPresentationRoom() != null
                        && room == project.getPresentationRoom().getNumber()))
                .toList();
        var common = new HashMap<Long, List<String>>();
        for (var project : assigned) {
            common.put(project.getId(), availability.schedulingSlots(project));
        }
        model.addAttribute("projects", assigned);
        model.addAttribute("filterRoom", room);
        model.addAttribute("rooms", PresentationRoom.values());
        model.addAttribute("common", common);
        model.addAttribute("days", List.of(Weekday.values()));
        model.addAttribute("hours", IntStream.range(9, 16).boxed().toList());
        return "coordinator/presentations";
    }

    @PostMapping("/{id}")
    public String schedule(@PathVariable Long id, @RequestParam String slot,
                           RedirectAttributes redirect) {
        return save(() -> availability.schedule(id, slot),
                "Presentation confirmed for project #" + id + ".", redirect);
    }

    @PostMapping("/{id}/room")
    public String assignRoom(@PathVariable Long id, @RequestParam int room, RedirectAttributes redirect) {
        return save(() -> availability.assignRoom(id, PresentationRoom.fromNumber(room)), null, redirect);
    }

    private String save(Runnable update, String message, RedirectAttributes redirect) {
        try {
            update.run();
            if (message != null) {
                redirect.addFlashAttribute("success", message);
            }
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("error", "That time is already booked for the professor or room.");
        }
        return "redirect:/coordinator/presentations";
    }
}
