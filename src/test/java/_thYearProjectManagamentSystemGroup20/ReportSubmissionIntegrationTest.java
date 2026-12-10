package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.repository.ReportDeadlineRepository;
import _thYearProjectManagamentSystemGroup20.repository.ReportSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end: real security, controllers, service and database. The deadline is
 * set through the coordinator endpoint, so the backend check runs with the real clock.
 */
@SpringBootTest(classes = Application.class)
@Transactional
class ReportSubmissionIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ReportDeadlineRepository deadlineRepository;

    @Autowired
    private ReportSubmissionRepository submissionRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        submissionRepository.deleteAll();
        deadlineRepository.deleteAll();
    }

    private void coordinatorSetsDeadline(LocalDateTime deadline) throws Exception {
        mockMvc.perform(post("/coordinator/reports/deadline")
                        .param("deadline", deadline.withNano(0).toString())
                        .with(user("coordinator").roles("COORDINATOR")).with(csrf()))
                .andExpect(redirectedUrl("/coordinator/reports"))
                .andExpect(flash().attributeExists("success"));
    }

    private void studentUploads(String username, String filename) throws Exception {
        mockMvc.perform(multipart("/student/report")
                        .file(new MockMultipartFile("file", filename, "application/pdf", "%PDF-1.7 hello".getBytes()))
                        .with(user(username).roles("STUDENT")).with(csrf()))
                .andExpect(redirectedUrl("/student/report"));
    }

    @Test
    void coordinatorSetsAndThenChangesTheDeadline() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(3));
        assertEquals(1, deadlineRepository.count());

        LocalDateTime later = LocalDateTime.now().plusDays(10).withNano(0);
        coordinatorSetsDeadline(later);

        assertEquals(1, deadlineRepository.count());
        assertEquals(later, deadlineRepository.findAll().get(0).getDeadline());
    }

    @Test
    void studentSubmissionBeforeDeadlineIsStored() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(1));

        studentUploads("student", "final.pdf");

        var saved = submissionRepository.findByStudentUsername("student").orElseThrow();
        assertEquals("final.pdf", saved.getOriginalFilename());
        assertArrayEquals("%PDF-1.7 hello".getBytes(), saved.getContent());
    }

    @Test
    void studentSubmissionAfterDeadlineIsRejectedAndNothingIsStored() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().minusMinutes(1));

        mockMvc.perform(multipart("/student/report")
                        .file(new MockMultipartFile("file", "late.pdf", "application/pdf", "%PDF-1.7 hello".getBytes()))
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(redirectedUrl("/student/report"))
                .andExpect(flash().attribute("error", "Report submissions are closed: the deadline has passed."));

        assertTrue(submissionRepository.findByStudentUsername("student").isEmpty());
    }

    @Test
    void closingTheDeadlineBlocksReplacingAnExistingReport() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(1));
        studentUploads("student", "first.pdf");

        coordinatorSetsDeadline(LocalDateTime.now().minusMinutes(1));
        studentUploads("student", "second.pdf");

        assertEquals("first.pdf", submissionRepository.findByStudentUsername("student").orElseThrow()
                .getOriginalFilename());
    }

    @Test
    void reopeningTheDeadlineLetsStudentsSubmitAgain() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().minusMinutes(1));
        studentUploads("student", "late.pdf");
        assertTrue(submissionRepository.findByStudentUsername("student").isEmpty());

        coordinatorSetsDeadline(LocalDateTime.now().plusDays(2));
        studentUploads("student", "ok.pdf");

        assertTrue(submissionRepository.findByStudentUsername("student").isPresent());
    }

    @Test
    void noDeadlineMeansNoSubmissions() throws Exception {
        studentUploads("student", "final.pdf");

        assertEquals(0, submissionRepository.count());
    }

    @Test
    void eachStudentKeepsTheirOwnReport() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(1));

        studentUploads("alice", "alice.pdf");
        studentUploads("bob", "bob.pdf");
        studentUploads("alice", "alice-v2.pdf");

        assertEquals(2, submissionRepository.count());
        assertEquals("alice-v2.pdf", submissionRepository.findByStudentUsername("alice").orElseThrow()
                .getOriginalFilename());
        assertEquals("bob.pdf", submissionRepository.findByStudentUsername("bob").orElseThrow()
                .getOriginalFilename());
    }

    @Test
    void nonPdfUploadIsRejected() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(1));

        mockMvc.perform(multipart("/student/report")
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()))
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(flash().attribute("error", "The report must be a PDF file."));

        assertEquals(0, submissionRepository.count());
    }

    @Test
    void closedBannerAndNoFormAreShownToStudentsAfterDeadline() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().minusDays(1));

        String html = mockMvc.perform(get("/student/report").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertTrue(html.contains("Submissions are closed"));
        assertFalse(html.contains("type=\"file\""));
    }

    // ===== Permissions =====

    @Test
    void onlyStudentsCanUploadAndOnlyCoordinatorsCanSetTheDeadline() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(1));
        var file = new MockMultipartFile("file", "x.pdf", "application/pdf", "%PDF-1.7 hello".getBytes());

        for (String role : new String[]{"COORDINATOR", "PROFESSOR"}) {
            mockMvc.perform(multipart("/student/report").file(file).with(user("u").roles(role)).with(csrf()))
                    .andExpect(status().isForbidden());
        }
        for (String role : new String[]{"STUDENT", "PROFESSOR"}) {
            mockMvc.perform(post("/coordinator/reports/deadline").param("deadline", "2030-01-01T00:00")
                            .with(user("u").roles(role)).with(csrf()))
                    .andExpect(status().isForbidden());
        }
        assertEquals(0, submissionRepository.count());
    }

    @Test
    void anonymousUsersAreSentToLogin() throws Exception {
        mockMvc.perform(get("/student/report")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/coordinator/reports")).andExpect(status().is3xxRedirection());
    }

    @Test
    void coordinatorCanListAndDownloadSubmissions() throws Exception {
        coordinatorSetsDeadline(LocalDateTime.now().plusDays(1));
        studentUploads("student", "final.pdf");
        Long id = submissionRepository.findByStudentUsername("student").orElseThrow().getId();

        mockMvc.perform(get("/coordinator/reports").with(user("coordinator").roles("COORDINATOR")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().string(org.hamcrest.Matchers.containsString("final.pdf")));
        mockMvc.perform(get("/coordinator/reports/" + id + "/download").with(user("coordinator").roles("COORDINATOR")))
                .andExpect(status().isOk())
                .andExpect(content().bytes("%PDF-1.7 hello".getBytes()));
    }
}
