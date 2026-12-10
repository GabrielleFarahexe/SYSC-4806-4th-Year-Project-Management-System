package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end workflows that cross the student, professor and coordinator features:
 * a student applies, the professor accepts / rejects / archives / deletes, and the
 * coordinator's student lists and the student's dashboard stay in sync.
 * Real app, real H2 database and security, rolled back after each test.
 */
@SpringBootTest(classes = Application.class)
@Transactional
class StudentAssignmentWorkflowTest {

    private static final String STUDENT = "wf-student";
    private static final String STUDENT_NAME = "Wendy Fields";
    private static final String PROFESSOR = "wf-prof";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        applicationRepository.deleteAll();
        projectRepository.deleteAll();
        studentRepository.deleteAll();
        // The coordinator roster also lists student logins; drop the demo one so it doesn't skew counts
        appUserRepository.findByUsername("student").ifPresent(appUserRepository::delete);

        // A student login linked to a coordinator-side student record by student number
        studentRepository.save(new Student("109999001", STUDENT_NAME, "wendy@cmail.carleton.ca",
                "Software Engineering", false));
        AppUser login = new AppUser(STUDENT, "{noop}password", Set.of(Role.STUDENT));
        login.setStudentNumber("109999001");
        appUserRepository.save(login);
    }

    private Project project(String title) {
        Project project = new Project(title, "Description of " + title, Set.of(), 3);
        project.setOwnerUsername(PROFESSOR);
        return projectRepository.save(project);
    }

    private static RequestPostProcessor student() {
        return SecurityMockMvcRequestPostProcessors.user(STUDENT).roles("STUDENT");
    }

    private static RequestPostProcessor professor() {
        return SecurityMockMvcRequestPostProcessors.user(PROFESSOR).roles("PROFESSOR");
    }

    private static RequestPostProcessor coordinator() {
        return SecurityMockMvcRequestPostProcessors.user("coordinator").roles("COORDINATOR");
    }

    private void apply(Project project) throws Exception {
        mockMvc.perform(post("/student/projects/{id}/apply", project.getId()).with(student()).with(csrf()))
                .andExpect(flash().attribute("success", "You applied to " + project.getTitle() + "."));
    }

    private Long applicationId() {
        return applicationRepository.findByStudentUsername(STUDENT).orElseThrow().getId();
    }

    private void expectUnassignedCount(long count) throws Exception {
        mockMvc.perform(get("/coordinator/dashboard").with(coordinator()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("unassignedCount", count));
    }

    @Test
    void acceptedStudentLeavesTheCoordinatorsUnassignedList() throws Exception {
        Project project = project("Drone Navigation");
        apply(project);

        // Applying alone does not assign the student
        expectUnassignedCount(1L);
        mockMvc.perform(get("/coordinator/students/unassigned").with(coordinator()))
                .andExpect(content().string(containsString(STUDENT_NAME)));

        mockMvc.perform(post("/professor/applications/{id}/accept", applicationId())
                        .with(professor()).with(csrf()))
                .andExpect(redirectedUrl("/professor/applications"))
                .andExpect(flash().attribute("successMessage", STUDENT + " was accepted to Drone Navigation."));

        expectUnassignedCount(0L);
        mockMvc.perform(get("/coordinator/students/unassigned").with(coordinator()))
                .andExpect(content().string(not(containsString(STUDENT_NAME))));
        mockMvc.perform(get("/coordinator/students").with(coordinator()))
                .andExpect(model().attribute("assignedCount", 1L))
                .andExpect(content().string(containsString(STUDENT_NAME)));
        mockMvc.perform(get("/student/dashboard").with(student()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Accepted")))
                .andExpect(content().string(containsString("Drone Navigation")));
    }

    @Test
    void rejectedStudentStaysUnassignedAndCanApplyElsewhere() throws Exception {
        Project first = project("Drone Navigation");
        Project second = project("Transit App");
        apply(first);

        mockMvc.perform(post("/professor/applications/{id}/reject", applicationId())
                        .with(professor()).with(csrf()))
                .andExpect(flash().attribute("successMessage", STUDENT + " was rejected from Drone Navigation."));

        expectUnassignedCount(1L);
        mockMvc.perform(get("/student/dashboard").with(student()))
                .andExpect(content().string(containsString("Not accepted")));

        apply(second);
        assertEquals(second.getId(),
                applicationRepository.findByStudentUsername(STUDENT).orElseThrow().getProject().getId());
    }

    @Test
    void deletingAProjectPutsItsAcceptedStudentBackOnTheUnassignedList() throws Exception {
        Project project = project("Drone Navigation");
        apply(project);
        mockMvc.perform(post("/professor/applications/{id}/accept", applicationId())
                .with(professor()).with(csrf()));
        expectUnassignedCount(0L);

        mockMvc.perform(post("/professor/projects/{id}/delete", project.getId()).with(professor()).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Project \"Drone Navigation\" was deleted."));

        expectUnassignedCount(1L);
        mockMvc.perform(get("/coordinator/students/unassigned").with(coordinator()))
                .andExpect(content().string(containsString(STUDENT_NAME)));
        assertEquals(ApplicationStatus.REJECTED,
                applicationRepository.findByStudentUsername(STUDENT).orElseThrow().getStatus());
        mockMvc.perform(get("/student/dashboard").with(student()))
                .andExpect(content().string(containsString("Not accepted")));
    }

    @Test
    void archivedProjectDropsFromCoordinatorCountAndRejectsNewApplications() throws Exception {
        Project kept = project("Transit App");
        Project archived = project("Drone Navigation");

        mockMvc.perform(get("/coordinator/dashboard").with(coordinator()))
                .andExpect(model().attribute("availableProjectCount", 2L));

        mockMvc.perform(post("/professor/projects/{id}/archive", archived.getId()).with(professor()).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Project \"Drone Navigation\" was archived."));

        mockMvc.perform(get("/coordinator/dashboard").with(coordinator()))
                .andExpect(model().attribute("availableProjectCount", 1L));
        mockMvc.perform(get("/student/projects").with(student()))
                .andExpect(content().string(containsString(kept.getTitle())))
                .andExpect(content().string(not(containsString("Drone Navigation"))));
        mockMvc.perform(post("/student/projects/{id}/apply", archived.getId()).with(student()).with(csrf()))
                .andExpect(flash().attribute("error", "That project is not available."));
    }
}
