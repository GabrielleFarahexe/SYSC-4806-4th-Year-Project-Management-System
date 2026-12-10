package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityController;
import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityService;
import _thYearProjectManagamentSystemGroup20.config.SecurityConfig;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.service.PresentationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for AvailabilityController: only the web layer is loaded, and
 * AvailabilityService is a Mockito mock.
 */
@WebMvcTest(AvailabilityController.class)
@Import(SecurityConfig.class)
@WithMockUser(username = "student", roles = "STUDENT")
class AvailabilityControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AvailabilityService availabilityService;

    @MockitoBean
    private PresentationService presentationService;

    private final Project project = new Project();

    @BeforeEach
    void setUp() {
        project.setId(1L);
        project.setTitle("Example project");
        when(presentationService.availabilityProjects("student", false, false)).thenReturn(List.of(project));
        when(presentationService.availabilityProjects("admin", false, false)).thenReturn(List.of(project));
        when(presentationService.availabilityProjects("admin", true, false)).thenReturn(List.of(project));
    }

    @Test
    void showAvailabilityLoadsSlotsForLoggedInUser() throws Exception {
        when(availabilityService.getAvailability("student", project, false)).thenReturn(List.of("MONDAY_9"));

        mockMvc.perform(get("/availability"))
                .andExpect(status().isOk())
                .andExpect(view().name("availability"))
                .andExpect(model().attribute("days", List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)))
                .andExpect(model().attribute("hours", List.of(9, 10, 11, 12, 13, 14, 15)))
                .andExpect(model().attribute("selectedSlots", List.of("MONDAY_9")));
    }

    @Test
    @WithMockUser(username = "admin", roles = {"STUDENT", "PROFESSOR", "COORDINATOR"})
    void studentAvailabilityKeepsStudentNavigationForMultiRoleUser() throws Exception {
        mockMvc.perform(get("/student/availability"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Browse Projects")))
                .andExpect(content().string(not(containsString("Add Project"))))
                .andExpect(content().string(containsString("action=\"/student/availability\"")));

        mockMvc.perform(post("/student/availability").with(csrf()).param("projectId", "1"))
                .andExpect(redirectedUrl("/student/availability?projectId=1"));

        mockMvc.perform(get("/professor/availability"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Add Project")));
    }

    @Test
    void saveAvailabilityPassesSlotsToService() throws Exception {
        mockMvc.perform(post("/availability").with(csrf()).param("projectId", "1")
                        .param("slots", "MONDAY_9", "FRIDAY_15"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/availability?projectId=1"))
                .andExpect(flash().attribute("success", "Availability saved successfully!"));

        verify(presentationService).saveAvailability(1L, "student", false, false, List.of("MONDAY_9", "FRIDAY_15"));
    }

    @Test
    void saveWithNoSlotsPassesEmptyList() throws Exception {
        mockMvc.perform(post("/availability").with(csrf()).param("projectId", "1"))
                .andExpect(status().is3xxRedirection());

        verify(presentationService).saveAvailability(1L, "student", false, false, List.of());
    }

    @Test
    void invalidSlotReturnsBadRequest() throws Exception {
        doThrow(new IllegalArgumentException("bad slot"))
                .when(presentationService).saveAvailability(eq(1L), eq("student"), eq(false), eq(false), anyList());

        mockMvc.perform(post("/availability").with(csrf()).param("projectId", "1")
                        .param("slots", "SUNDAY_3"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postWithoutCsrfIsRejected() throws Exception {
        mockMvc.perform(post("/availability").param("slots", "MONDAY_9"))
                .andExpect(status().isForbidden());

        verify(presentationService, never()).saveAvailability(any(), any(), eq(false), eq(false), anyList());
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void coordinatorCannotAccessAvailability() throws Exception {
        mockMvc.perform(get("/availability"))
                .andExpect(status().isForbidden());
    }
}
