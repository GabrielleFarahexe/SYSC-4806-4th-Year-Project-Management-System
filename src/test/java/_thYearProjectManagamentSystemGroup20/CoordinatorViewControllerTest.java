package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;

import java.util.Set;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.hamcrest.Matchers.not;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "coord", roles = "COORDINATOR")
class CoordinatorViewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private ProjectRepository projects;

    @BeforeEach
    void clearStudents() {
        studentRepository.deleteAll();
        // The roster also lists student logins; drop the demo one so counts only reflect each test's data
        users.findByUsername("student").ifPresent(users::delete);
    }

    @Test
    void dashboardShowsStudentCountsAndQuickActions() throws Exception {
        studentRepository
                .save(new Student("101200001", "Jane Doe", "jane@cmail.carleton.ca", "Software Engineering", true));
        studentRepository
                .save(new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Computer Systems", false));
        studentRepository
                .save(new Student("101200003", "Alice Bob", "alice@cmail.carleton.ca", "Sotware Engineering", false));

        mockMvc.perform(get("/coordinator/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/dashboard"))
                .andExpect(model().attribute("totalStudents", 3L))
                .andExpect(model().attribute("unassignedCount", 2L))
                .andExpect(model().attributeExists("unassignedStudents"))
                .andExpect(content().string(containsString("Total Students")))
                .andExpect(content().string(containsString("Students without Project")))
                .andExpect(content().string(containsString("Projects")))
                .andExpect(content().string(containsString("Presentations Scheduled")))
                .andExpect(content().string(containsString("Find Students without Project")))
                .andExpect(content().string(not(containsString("Allocate Presentations"))))
                .andExpect(content().string(not(containsString("Set Report Deadline"))))
                .andExpect(content().string(not(containsString("Send Reminder Emails"))));
    }

    @Test
    void dashboardWithNoStudentsShowsZeroCounts() throws Exception {
        users.findByUsername("student").ifPresent(users::delete);
        mockMvc.perform(get("/coordinator/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/dashboard"))
                .andExpect(model().attribute("totalStudents", 0L))
                .andExpect(model().attribute("unassignedCount", 0L));
    }

    // ----- All students page -----

    @Test
    void studentsPageListsEveryStudentWithTheirProjectStatus() throws Exception {
        studentRepository
                .save(new Student("101200001", "Jane Doe", "jane@cmail.carleton.ca", "Software Engineering", true));
        studentRepository
                .save(new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Computer Systems", false));

        mockMvc.perform(get("/coordinator/students"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/students"))
                .andExpect(model().attribute("assignedCount", 1L))
                .andExpect(model().attribute("unassignedCount", 1L))
                .andExpect(content().string(containsString("Jane Doe")))
                .andExpect(content().string(containsString("John Doe")))
                .andExpect(content().string(containsString("Assigned")))
                .andExpect(content().string(containsString("Unassigned")));
    }

    @Test
    void studentsPageWithNoStudentsShowsEmptyMessage() throws Exception {
        mockMvc.perform(get("/coordinator/students"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("assignedCount", 0L))
                .andExpect(model().attribute("unassignedCount", 0L))
                .andExpect(content().string(containsString("No students found.")));
    }

    // ----- Students without a project page -----

    @Test
    void unassignedPageListsOnlyStudentsWithoutAProject() throws Exception {
        studentRepository
                .save(new Student("101200001", "Jane Doe", "jane@cmail.carleton.ca", "Software Engineering", true));
        studentRepository
                .save(new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Computer Systems", false));

        mockMvc.perform(get("/coordinator/students/unassigned"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/unassigned-students"))
                .andExpect(content().string(containsString("John Doe")))
                .andExpect(content().string(containsString("Computer Systems")))
                .andExpect(content().string(containsString("Send Reminder")))
                .andExpect(content().string(not(containsString("Jane Doe"))));
    }

    @Test
    void unassignedPageWhenEveryStudentHasAProjectShowsEmptyState() throws Exception {
        studentRepository
                .save(new Student("101200001", "Jane Doe", "jane@cmail.carleton.ca", "Software Engineering", true));

        mockMvc.perform(get("/coordinator/students/unassigned"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No unassigned students found.")))
                .andExpect(content().string(not(containsString("Jane Doe"))));
    }

    // ----- Reminders -----

    @Test
    void sendingAReminderShowsWhoItWasSentTo() throws Exception {
        Student john = studentRepository
                .save(new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Computer Systems", false));

        mockMvc.perform(post("/coordinator/students/{id}/remind", john.getId()).with(csrf()))
                .andExpect(redirectedUrl("/coordinator/students/unassigned"))
                .andExpect(flash().attribute("reminderMessage",
                        "Reminder sent to John Doe (john@cmail.carleton.ca)"));
    }

    @Test
    void reminderBannerIsShownOnTheUnassignedPage() throws Exception {
        studentRepository
                .save(new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Computer Systems", false));

        mockMvc.perform(get("/coordinator/students/unassigned")
                        .flashAttr("reminderMessage", "Reminder sent to John Doe (john@cmail.carleton.ca)"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reminder sent to John Doe (john@cmail.carleton.ca)")));
    }

    @Test
    void reminderForAMissingStudentRedirectsWithoutAMessage() throws Exception {
        mockMvc.perform(post("/coordinator/students/{id}/remind", 999_999L).with(csrf()))
                .andExpect(redirectedUrl("/coordinator/students/unassigned"))
                .andExpect(flash().attributeCount(0));
    }

    @Test
    void studentsPageShowsAcceptedProjectWithoutProfileAndHidesLegacyFixture() throws Exception {
        studentRepository.save(new Student("101200001", "Maya Chen", "maya.chen@example.com",
                "Software Engineering", false));
        users.save(new AppUser("student-without-profile", "unused", Set.of(Role.STUDENT)));
        Project project = new Project("Database Project", "Description", Set.of(), 1);
        project.setOwnerUsername("professor");
        var application = new _thYearProjectManagamentSystemGroup20.model.Application(
                "student-without-profile", projects.save(project));
        application.setStatus(ApplicationStatus.ACCEPTED);
        applications.save(application);

        mockMvc.perform(get("/coordinator/students"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("student-without-profile")))
                .andExpect(content().string(containsString("Database Project")))
                .andExpect(content().string(not(containsString("Maya Chen"))));
        mockMvc.perform(get("/coordinator/students/unassigned"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("student-without-profile"))))
                .andExpect(content().string(not(containsString("Software Eng."))));
    }
}
