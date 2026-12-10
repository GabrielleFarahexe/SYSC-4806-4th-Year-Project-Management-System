package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.config.SecurityConfig;
import _thYearProjectManagamentSystemGroup20.controller.CoordinatorReportController;
import _thYearProjectManagamentSystemGroup20.model.ReportSubmission;
import _thYearProjectManagamentSystemGroup20.service.ReportSubmissionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Web-layer tests for CoordinatorReportController; ReportSubmissionService is a Mockito mock. */
@WebMvcTest(CoordinatorReportController.class)
@Import(SecurityConfig.class)
@WithMockUser(username = "coordinator", roles = "COORDINATOR")
class CoordinatorReportControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportSubmissionService reportService;

    @Test
    void reportsPageShowsCurrentDeadline() throws Exception {
        when(reportService.getDeadline()).thenReturn(Optional.of(LocalDateTime.of(2026, 12, 20, 23, 59)));
        when(reportService.isOpen()).thenReturn(true);
        when(reportService.listSubmissions()).thenReturn(List.of());

        mockMvc.perform(get("/coordinator/reports"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/reports"))
                .andExpect(content().string(containsString("Dec 20, 2026")))
                .andExpect(content().string(containsString("value=\"2026-12-20T23:59\"")))
                .andExpect(content().string(containsString("No reports have been submitted yet.")));
    }

    @Test
    void reportsPageSaysWhenNoDeadlineIsSet() throws Exception {
        when(reportService.getDeadline()).thenReturn(Optional.empty());
        when(reportService.isOpen()).thenReturn(false);
        when(reportService.listSubmissions()).thenReturn(List.of());

        mockMvc.perform(get("/coordinator/reports"))
                .andExpect(content().string(containsString("No deadline is set")));
    }

    @Test
    void coordinatorCanSetTheDeadline() throws Exception {
        mockMvc.perform(post("/coordinator/reports/deadline").param("deadline", "2026-12-20T23:59").with(csrf()))
                .andExpect(redirectedUrl("/coordinator/reports"))
                .andExpect(flash().attributeExists("success"));

        verify(reportService).setDeadline(LocalDateTime.of(2026, 12, 20, 23, 59), "coordinator");
    }

    @Test
    void blankDeadlineIsRejected() throws Exception {
        mockMvc.perform(post("/coordinator/reports/deadline").param("deadline", "").with(csrf()))
                .andExpect(redirectedUrl("/coordinator/reports"))
                .andExpect(flash().attributeExists("error"));

        verify(reportService, never()).setDeadline(any(), any());
    }

    @Test
    void malformedDeadlineIsRejectedNotAServerError() throws Exception {
        mockMvc.perform(post("/coordinator/reports/deadline").param("deadline", "next friday").with(csrf()))
                .andExpect(redirectedUrl("/coordinator/reports"))
                .andExpect(flash().attribute("error", "That is not a valid date and time."));

        verify(reportService, never()).setDeadline(any(), any());
    }

    @Test
    void coordinatorCanDownloadASubmittedReport() throws Exception {
        ReportSubmission s = new ReportSubmission("student", "mine.pdf", "%PDF-1.7 x".getBytes(),
                LocalDateTime.of(2026, 12, 5, 10, 0));
        when(reportService.findById(7L)).thenReturn(Optional.of(s));

        mockMvc.perform(get("/coordinator/reports/7/download"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("mine.pdf")));
    }

    @Test
    void downloadingAMissingReportIs404() throws Exception {
        when(reportService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/coordinator/reports/99/download")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "student", roles = "STUDENT")
    void studentCannotSetTheDeadlineOrSeeSubmissions() throws Exception {
        mockMvc.perform(post("/coordinator/reports/deadline").param("deadline", "2026-12-20T23:59").with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/coordinator/reports")).andExpect(status().isForbidden());
        mockMvc.perform(get("/coordinator/reports/1/download")).andExpect(status().isForbidden());

        verify(reportService, never()).setDeadline(any(), any());
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void professorCannotSetTheDeadline() throws Exception {
        mockMvc.perform(post("/coordinator/reports/deadline").param("deadline", "2026-12-20T23:59").with(csrf()))
                .andExpect(status().isForbidden());
    }
}
