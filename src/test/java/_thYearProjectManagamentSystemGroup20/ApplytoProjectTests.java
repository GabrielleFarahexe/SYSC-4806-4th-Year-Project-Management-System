package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.Application;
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
                .andExpect(model().attribute("myApplications", hasSize(1)))
                .andExpect(content().string(containsString("Pending")));
    }

    @Test
    void browsePageShowsSpotsLeft() throws Exception {
        Project project = save("Drone Navigation", 3);
        project.assignTeam("professor", Set.of("other"));

        mockMvc.perform(get("/student/projects").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 spots left")));
    }

    @Test
    void fullProjectRejectsApplication() throws Exception {
        Project project = save("Drone Navigation", 1);
        project.assignTeam("professor", Set.of("other"));

        mockMvc.perform(post("/student/projects/{id}/apply", project.getId())
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(redirectedUrl("/student/projects"))
                .andExpect(flash().attribute("error", "This project is full."));

        assertFalse(applicationRepository.existsByStudentUsername("student"));
    }

    @Test
    void assignedStudentCannotApplyToAnotherProject() throws Exception {
        Project assigned = save("Assigned project", 3);
        assigned.assignTeam("professor", Set.of("student"));
        Project other = save("Other project", 3);

        mockMvc.perform(get("/student/projects").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("disabled=\"disabled\">Apply</button>")));

        mockMvc.perform(post("/student/projects/{id}/apply", other.getId())
                        .with(user("student").roles("STUDENT")).with(csrf()))
                .andExpect(redirectedUrl("/student/projects"))
                .andExpect(flash().attribute("error", "You are already assigned to a project."));

        assertFalse(applicationRepository.existsByStudentUsername("student"));
    }

    @Test
    void studentCanApplyToMultipleProjectsUntilProfessorApproves() throws Exception {
        Project first = save("Drone Navigation", 3);
        first.assignProfessor("first-professor");
        Project second = save("Transit App", 3);
        second.assignProfessor("second-professor");
        var student = user("student").roles("STUDENT");

        for (Project project : java.util.List.of(first, second)) {
            mockMvc.perform(post("/student/projects/{id}/apply", project.getId()).with(student).with(csrf()))
                    .andExpect(flash().attributeExists("success"));
        }
        mockMvc.perform(post("/student/projects/{id}/apply", first.getId()).with(student).with(csrf()))
                .andExpect(flash().attribute("error", "You have already applied to this project."));
        var applications = applicationRepository.findByStudentUsernameOrderByAppliedAtDesc("student");
        var firstApplication = applications.stream()
                .filter(application -> application.getProject().getId().equals(first.getId()))
                .findFirst().orElseThrow();
        var firstProfessor = user("first-professor").roles("PROFESSOR");
        mockMvc.perform(get("/professor").with(firstProfessor))
                .andExpect(model().attribute("totalApplications", 1L));
        mockMvc.perform(get("/professor").with(user("admin").roles("ADMIN", "PROFESSOR")))
                .andExpect(model().attribute("totalApplications", 2L));
        mockMvc.perform(get("/professor/applications").with(firstProfessor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Drone Navigation")))
                .andExpect(content().string(not(containsString("Transit App"))));
        String approveUrl = "/professor/applications/" + firstApplication.getId() + "/approve";
        mockMvc.perform(post(approveUrl).with(user("second-professor").roles("PROFESSOR")).with(csrf()))
                .andExpect(flash().attribute("error", "Application not found."));
        mockMvc.perform(post(approveUrl).with(firstProfessor).with(csrf()))
                .andExpect(flash().attributeExists("success"));

        assertEquals(first.getId(), projectRepository.findByMemberUsernamesContaining("student").orElseThrow().getId());
        assertEquals(Application.Status.APPROVED, firstApplication.getStatus());
        mockMvc.perform(get("/professor").with(firstProfessor))
                .andExpect(model().attribute("totalApplications", 0L));
        mockMvc.perform(get("/professor").with(user("admin").roles("ADMIN", "PROFESSOR")))
                .andExpect(model().attribute("totalApplications", 0L));
        assertTrue(applications.stream().anyMatch(application -> application.getStatus() == Application.Status.CLOSED));
        mockMvc.perform(get("/student/projects").with(student))
                .andExpect(content().string(containsString("disabled=\"disabled\">Apply</button>")));
    }

    @Test
    void adminCanSeeAllProjectsAndApproveWithoutTakingOwnership() throws Exception {
        Project first = save("First project", 3);
        first.assignProfessor("first-professor");
        Project second = save("Second project", 3);
        second.assignProfessor("second-professor");
        var application = applicationRepository.save(new Application("student", second));
        var professor = user("first-professor").roles("PROFESSOR");
        var admin = user("site-admin").roles("ADMIN", "PROFESSOR");

        mockMvc.perform(get("/professor/projects").with(professor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("First project")))
                .andExpect(content().string(not(containsString("Second project"))));
        mockMvc.perform(get("/professor/projects").with(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("First project")))
                .andExpect(content().string(containsString("Second project")));
        mockMvc.perform(get("/professor/applications").with(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Second project")))
                .andExpect(content().string(containsString("second-professor")));
        mockMvc.perform(post("/professor/applications/{id}/approve", application.getId()).with(admin).with(csrf()))
                .andExpect(flash().attributeExists("success"));

        assertEquals("second-professor", second.getProfessorUsername());
        assertTrue(second.getMemberUsernames().contains("student"));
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
}