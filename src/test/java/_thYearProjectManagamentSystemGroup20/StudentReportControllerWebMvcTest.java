package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.config.SecurityConfig;
import _thYearProjectManagamentSystemGroup20.controller.StudentReportController;
import _thYearProjectManagamentSystemGroup20.model.ReportSubmission;
import _thYearProjectManagamentSystemGroup20.service.ReportSubmissionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Web-layer tests for StudentReportController; ReportSubmissionService is a Mockito mock. */
@WebMvcTest(StudentReportController.class)
@Import(SecurityConfig.class)
@WithMockUser(username = "student", roles = "STUDENT")
class StudentReportControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReportSubmissionService reportService;

    private static MockMultipartFile pdfFile() {
        return new MockMultipartFile("file", "final.pdf", "application/pdf", "%PDF-1.7 x".getBytes());
    }

    @Test
    void openPageShowsDeadlineAndUploadForm() throws Exception {
        when(reportService.getDeadline()).thenReturn(Optional.of(LocalDateTime.of(2026, 12, 20, 23, 59)));
        when(reportService.isOpen()).thenReturn(true);
        when(reportService.getSubmission("student")).thenReturn(Optional.empty());

        mockMvc.perform(get("/student/report"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/report"))
                .andExpect(content().string(containsString("Dec 20, 2026")))
                .andExpect(content().string(containsString("type=\"file\"")))
                .andExpect(content().string(not(containsString("Submissions are closed"))));
    }

    @Test
    void closedPageExplainsSubmissionsAreClosedAndHidesTheForm() throws Exception {
        when(reportService.getDeadline()).thenReturn(Optional.of(LocalDateTime.of(2026, 12, 1, 9, 0)));
        when(reportService.isOpen()).thenReturn(false);
        when(reportService.getSubmission("student")).thenReturn(Optional.empty());

        mockMvc.perform(get("/student/report"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Submissions are closed")))
                .andExpect(content().string(not(containsString("type=\"file\""))));
    }

    @Test
    void pageSaysClosedWhenNoDeadlineIsSet() throws Exception {
        when(reportService.getDeadline()).thenReturn(Optional.empty());
        when(reportService.isOpen()).thenReturn(false);
        when(reportService.getSubmission("student")).thenReturn(Optional.empty());

        mockMvc.perform(get("/student/report"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("has not set a deadline")))
                .andExpect(content().string(not(containsString("type=\"file\""))));
    }

    @Test
    void pageShowsExistingSubmission() throws Exception {
        ReportSubmission mine = new ReportSubmission("student", "mine.pdf", "%PDF-1".getBytes(),
                LocalDateTime.of(2026, 12, 5, 10, 0));
        when(reportService.getDeadline()).thenReturn(Optional.of(LocalDateTime.of(2026, 12, 20, 23, 59)));
        when(reportService.isOpen()).thenReturn(true);
        when(reportService.getSubmission("student")).thenReturn(Optional.of(mine));

        mockMvc.perform(get("/student/report"))
                .andExpect(content().string(containsString("mine.pdf")))
                .andExpect(content().string(containsString("Replace Your Report")));
    }

    @Test
    void uploadPassesTheLoggedInStudentAndFileToTheService() throws Exception {
        mockMvc.perform(multipart("/student/report").file(pdfFile()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/report"))
                .andExpect(flash().attributeExists("success"));

        verify(reportService).submit(eq("student"), eq("final.pdf"), any(byte[].class));
    }

    @Test
    void rejectedUploadShowsTheServiceMessage() throws Exception {
        when(reportService.submit(eq("student"), any(), any(byte[].class)))
                .thenThrow(new IllegalStateException("Report submissions are closed: the deadline has passed."));

        mockMvc.perform(multipart("/student/report").file(pdfFile()).with(csrf()))
                .andExpect(redirectedUrl("/student/report"))
                .andExpect(flash().attribute("error", "Report submissions are closed: the deadline has passed."))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    void uploadWithoutAFileIsRejectedWithoutCallingTheService() throws Exception {
        mockMvc.perform(multipart("/student/report").with(csrf()))
                .andExpect(redirectedUrl("/student/report"))
                .andExpect(flash().attributeExists("error"));

        verify(reportService, never()).submit(any(), any(), any());
    }

    @Test
    void uploadWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(multipart("/student/report").file(pdfFile()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void coordinatorCannotUploadOrViewTheStudentPage() throws Exception {
        mockMvc.perform(get("/student/report")).andExpect(status().isForbidden());
        mockMvc.perform(multipart("/student/report").file(pdfFile()).with(csrf()))
                .andExpect(status().isForbidden());
        verify(reportService, never()).submit(any(), any(), any());
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void professorCannotUpload() throws Exception {
        mockMvc.perform(multipart("/student/report").file(pdfFile()).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
