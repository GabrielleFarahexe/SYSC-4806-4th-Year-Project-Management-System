package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.service.ReportSubmissionService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

/** Student side of final report submission. /student/** is already STUDENT-only in SecurityConfig. */
@Controller
public class StudentReportController {

    private final ReportSubmissionService reportService;

    public StudentReportController(ReportSubmissionService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/student/report")
    public String viewReport(Model model, Authentication authentication) {
        model.addAttribute("deadline", reportService.getDeadline().orElse(null));
        model.addAttribute("open", reportService.isOpen());
        model.addAttribute("mySubmission", reportService.getSubmission(authentication.getName()).orElse(null));
        return "student/report";
    }

    // Upload button, then back to the page with a message
    @PostMapping("/student/report")
    public String submitReport(@RequestParam(name = "file", required = false) MultipartFile file,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        try {
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("Please choose a file to upload.");
            }
            reportService.submit(authentication.getName(), file.getOriginalFilename(), file.getBytes());
            redirectAttributes.addFlashAttribute("success", "Your final report was submitted.");
        } catch (IllegalStateException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        } catch (IOException e) {
            redirectAttributes.addFlashAttribute("error", "The file could not be read. Please try again.");
        }
        return "redirect:/student/report";
    }

    // Spring rejects files over spring.servlet.multipart.max-file-size before submitReport runs
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String tooLarge(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error", "The report must be 10 MB or smaller.");
        return "redirect:/student/report";
    }
}
