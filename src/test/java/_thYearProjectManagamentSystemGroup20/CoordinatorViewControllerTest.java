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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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