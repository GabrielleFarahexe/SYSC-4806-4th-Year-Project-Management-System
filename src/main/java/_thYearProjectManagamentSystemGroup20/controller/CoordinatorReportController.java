package _thYearProjectManagamentSystemGroup20.controller;

import _thYearProjectManagamentSystemGroup20.model.ReportSubmission;
import _thYearProjectManagamentSystemGroup20.service.ReportSubmissionService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/** Coordinator side of final reports. /coordinator/** is already COORDINATOR-only in SecurityConfig. */
@Controller
public class CoordinatorReportController {

    private final ReportSubmissionService reportService;

    public CoordinatorReportController(ReportSubmissionService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/coordinator/reports")
    public String reports(Model model) {
        model.addAttribute("deadline", reportService.getDeadline().orElse(null));
        model.addAttribute("open", reportService.isOpen());
        model.addAttribute("submissions", reportService.listSubmissions());
        return "coordinator/reports";
    }

    // datetime-local sends e.g. 2026-12-10T23:59
    @PostMapping("/coordinator/reports/deadline")
    public String setDeadline(@RequestParam(required = false) String deadline,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        try {
            if (deadline == null || deadline.isBlank()) {
                throw new IllegalArgumentException("Please choose a deadline.");
            }
            reportService.setDeadline(LocalDateTime.parse(deadline.trim()), authentication.getName());
            redirectAttributes.addFlashAttribute("success", "The report deadline was saved.");
        } catch (DateTimeParseException e) {
            redirectAttributes.addFlashAttribute("error", "That is not a valid date and time.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/coordinator/reports";
    }

    @GetMapping("/coordinator/reports/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        return reportService.findById(id)
                .map(this::pdfResponse)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<byte[]> pdfResponse(ReportSubmission submission) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(submission.getOriginalFilename()).build().toString())
                .body(submission.getContent());
    }
}
