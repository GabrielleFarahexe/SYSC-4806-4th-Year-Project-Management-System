package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.Reminders.ReminderService;
import _thYearProjectManagamentSystemGroup20.config.SecurityConfig;
import _thYearProjectManagamentSystemGroup20.controller.CoordinatorViewController;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import _thYearProjectManagamentSystemGroup20.service.CoordinatorStudentService;
import _thYearProjectManagamentSystemGroup20.service.CoordinatorStudentService.StudentRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for CoordinatorViewController: only the web layer is loaded, and
 * the repositories and service are Mockito mocks.
 */
@WebMvcTest(CoordinatorViewController.class)
@Import(SecurityConfig.class)
@WithMockUser(roles = "COORDINATOR")
class CoordinatorViewControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StudentRepository studentRepository;

    @MockitoBean
    private ProjectRepository projectRepository;

    @MockitoBean
    private ReminderService reminderService;

    @Test
    void dashboardShowsStudentAndAvailableProjectCounts() throws Exception {
        List<Student> unassigned = List.of(
                new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Software Engieering", false));
        when(studentRepository.count()).thenReturn(3L);
        when(projectRepository.countByStatus(ProjectStatus.ACTIVE)).thenReturn(5L);
        when(studentRepository.countByAssigned(false)).thenReturn(1L);
        when(reminderService.getUnassignedStudentsFromDb()).thenReturn(unassigned);
    private CoordinatorStudentService roster;

    @Test
    void dashboardShowsStudentAndAvailableProjectCounts() throws Exception {
        List<StudentRow> unassigned = List.of(
                new StudentRow(2L, "John Doe", "Software Engineering", false, null));
        when(roster.listStudents(false, "user")).thenReturn(List.of(
                new StudentRow(1L, "Jane Doe", "Software Engineering", true, "Drone Swarm"),
                unassigned.getFirst(),
                new StudentRow(3L, "Alice", "Computer Systems", true, "Campus Tracker")));
        when(projectRepository.countByDemoProjectAndStatus(false, ProjectStatus.ACTIVE)).thenReturn(5L);

        mockMvc.perform(get("/coordinator/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/dashboard"))
                .andExpect(model().attribute("totalStudents", 3L))
                .andExpect(model().attribute("availableProjectCount", 5L))
                .andExpect(content().string(matchesPattern(
                        "(?s).*<div class=\"stat-value\">5</div>\\s*<div class=\"stat-label\">Available Projects</div>.*")))
                .andExpect(model().attribute("unassignedCount", 1L))
                .andExpect(model().attribute("unassignedStudents", unassigned));
    }

    @Test
    void studentsPageShowsEachStudentWithTheirProjectStatus() throws Exception {
        when(roster.listStudents(false, "user")).thenReturn(List.of(
                new StudentRow(1L, "Jane Doe", "Software Engineering", true, "Drone Swarm"),
                new StudentRow(2L, "John Doe", "Software Engineering", false, null)));

        mockMvc.perform(get("/coordinator/students"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/students"))
                .andExpect(content().string(containsString("Assigned <strong>1</strong>")))
                .andExpect(content().string(containsString("Unassigned <strong>1</strong>")))
                .andExpect(content().string(matchesPattern("(?s).*<td>Jane Doe</td>\\s*<td>Assigned</td>\\s*<td>Drone Swarm</td>.*")))
                .andExpect(content().string(matchesPattern("(?s).*<td>John Doe</td>\\s*<td>Unassigned</td>.*")));
    }

    @Test
    void remindersPageLoadsUnassignedStudentsAndDefaults() throws Exception {
        List<Student> unassigned = List.of(
                new Student("101200002", "John Doe", "john@cmail.carleton.ca", "Software Engineering", false));
        when(reminderService.getUnassignedStudentsFromDb()).thenReturn(unassigned);

        mockMvc.perform(get("/coordinator/reminders"))
                .andExpect(status().isOk())
                .andExpect(view().name("coordinator/reminders"))
                .andExpect(model().attribute("unassignedStudents", unassigned))
                .andExpect(model().attribute("subject", ReminderService.DEFAULT_SUBJECT))
                .andExpect(model().attribute("message", ReminderService.DEFAULT_MESSAGE));
    }

    @Test
    void postRemindersWithoutStudentsRedirectsWithError() throws Exception {
        mockMvc.perform(post("/coordinator/reminders")
                        .with(csrf())
                        .param("subject", "Custom Subject")
                        .param("message", "Custom Body"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/coordinator/reminders"))
                .andExpect(flash().attribute("errorMessage", "Please select at least one student."));
    }

    @Test
    void postRemindersWithSelectedStudentsSendsMessagesAndShowsConfirmation() throws Exception {
        when(reminderService.sendReminders(List.of(1L, 2L), "Deadline Notice", "Pick a project soon."))
                .thenReturn(2);

        mockMvc.perform(post("/coordinator/reminders")
                        .with(csrf())
                        .param("studentIds", "1", "2")
                        .param("subject", "Deadline Notice")
                        .param("message", "Pick a project soon."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/coordinator/reminders"))
                .andExpect(flash().attribute("reminderMessage", "Message sent to 2 student(s)."));

        verify(reminderService).sendReminders(List.of(1L, 2L), "Deadline Notice", "Pick a project soon.");
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotAccessCoordinatorDashboard() throws Exception {
        mockMvc.perform(get("/coordinator/dashboard"))
                .andExpect(status().isForbidden());
    }
}