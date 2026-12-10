package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Integration tests: real app, real H2 database and security, rolled back after each test
@SpringBootTest(classes = _thYearProjectManagamentSystemGroup20.Application.class)
@Transactional
class ApplyToProjectTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        applicationRepository.deleteAll();
        projectRepository.deleteAll();
    }

    private Project save(String title, int capacity) {
        return projectRepository.save(new Project(title, "Description of " + title, Set.of(), capacity));
    }

    @Test
    void studentCanApplyAndSeesItOnDashboard() throws Exception {
        Project project = save("Drone Navigation", 3);

        mockMvc.perform(post("/student/projects/{id}/apply", project.getId())
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(redirectedUrl("/student/projects"))
                .andExpect(flash().attribute("success", "You applied to Drone Navigation."));

        assertTrue(applicationRepository.existsByStudentUsername("student"));

        mockMvc.perform(get("/student/dashboard").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("myApplication", hasProperty("studentUsername", is("student"))))
                .andExpect(content().string(containsString("Pending")));
    }

    @Test
    void browsePageShowsSpotsLeft() throws Exception {
        Project project = save("Drone Navigation", 3);
        applicationRepository.save(new Application("other", project));

        mockMvc.perform(get("/student/projects").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 spots left")));
    }

    @Test
    void fullProjectRejectsApplication() throws Exception {
        Project project = save("Drone Navigation", 1);
        applicationRepository.save(new Application("other", project));

        mockMvc.perform(post("/student/projects/{id}/apply", project.getId())
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(redirectedUrl("/student/projects"))
                .andExpect(flash().attribute("error", "This project is full."));

        assertFalse(applicationRepository.existsByStudentUsername("student"));
    }

    @Test
    void studentCannotApplyTwice() throws Exception {
        Project first = save("Drone Navigation", 3);
        Project second = save("Transit App", 3);
        applicationRepository.save(new Application("student", first));

        mockMvc.perform(post("/student/projects/{id}/apply", second.getId())
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(flash().attribute("error", "You have already applied to a project."));

        assertEquals(first.getId(),
                applicationRepository.findByStudentUsername("student").orElseThrow().getProject().getId());
    }

    @Test
    void professorCannotApply() throws Exception {
        Project project = save("Drone Navigation", 3);

        mockMvc.perform(post("/student/projects/{id}/apply", project.getId())
                        .with(user("prof").roles("PROFESSOR")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void applyWithoutCsrfTokenIsRejected() throws Exception {
        Project project = save("Drone Navigation", 3);

        mockMvc.perform(post("/student/projects/{id}/apply", project.getId())
                        .with(user("student").roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectedStudentSeesItAndCanApplyElsewhere() throws Exception {
        Project first = save("Drone Navigation", 3);
        Project second = save("Transit App", 3);
        Application rejected = new Application("student", first);
        rejected.setStatus(ApplicationStatus.REJECTED);
        applicationRepository.save(rejected);

        mockMvc.perform(get("/student/dashboard").with(user("student").roles("STUDENT")))
                .andExpect(content().string(containsString("Not accepted")));

        mockMvc.perform(post("/student/projects/{id}/apply", second.getId())
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(flash().attribute("success", "You applied to Transit App."));

        Application current = applicationRepository.findByStudentUsername("student").orElseThrow();
        assertEquals(second.getId(), current.getProject().getId());
        assertTrue(current.isPending());
    }
}
