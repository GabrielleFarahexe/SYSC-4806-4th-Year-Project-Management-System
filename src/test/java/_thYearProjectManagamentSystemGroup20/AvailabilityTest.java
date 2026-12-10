package _thYearProjectManagamentSystemGroup20;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityService;

import java.util.List;
import _thYearProjectManagamentSystemGroup20.Availability.Weekday;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.PresentationRoom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest(classes = Application.class)
@Transactional
class AvailabilityTest {

	@Autowired
	private AvailabilityService availabilityService;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;
    private Long projectId;

	@Autowired
    private ProjectRepository projects;

    @BeforeEach
	void setUp() {
		var project = new _thYearProjectManagamentSystemGroup20.model.Project("Team", "Test project", java.util.Set.of(), 2);
        project.assignTeam("professor", java.util.Set.of("student", "teammate"));
        projectId = projects.save(project).getId();
        availabilityService.saveAvailability("professor", projectId, List.of("MONDAY_9", "FRIDAY_15", "THURSDAY_14"));
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity()).build();
	}

	@Test
	void userWithoutRoleCannotAccessAvailability() throws Exception {
		mockMvc.perform(get("/availability").with(user("user")))
				.andExpect(status().isForbidden());
	}

	@Test
	void anonymousUserIsRedirectedToLogin() throws Exception {
		mockMvc.perform(get("/availability").accept(org.springframework.http.MediaType.TEXT_HTML))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void availabilityPageShowsSavedSlotsAndSchedule() throws Exception {
		availabilityService.saveTeamSlots("student", List.of("MONDAY_9", "FRIDAY_15"));

		mockMvc.perform(get("/availability").with(user("student").roles("STUDENT")))
				.andExpect(status().isOk())
				.andExpect(view().name("availability"))
				.andExpect(model().attribute("days", List.of(Weekday.MONDAY, Weekday.TUESDAY,
						Weekday.WEDNESDAY, Weekday.THURSDAY, Weekday.FRIDAY)))
				.andExpect(model().attribute("hours", List.of(9, 10, 11, 12, 13, 14, 15)))
				.andExpect(model().attribute("selectedSlots",
						org.hamcrest.Matchers.containsInAnyOrder("MONDAY_9", "FRIDAY_15")));
	}

	@Test
	void submittingAvailabilitySavesSlotsForAuthenticatedUser() throws Exception {
		mockMvc.perform(post("/availability").with(user("student").roles("STUDENT"))
				.with(csrf()).param("slots", "MONDAY_9", "THURSDAY_14"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/availability"))
				.andExpect(flash().attribute("success", "Availability saved successfully!"));

		assertThat(availabilityService.teamSlots("teammate"))
				.containsExactlyInAnyOrder("MONDAY_9", "THURSDAY_14");
	}

    @Test
    void coordinatorSchedulesCommonTimeAndReservesItAcrossProfessorProjects() throws Exception {
        var other = new _thYearProjectManagamentSystemGroup20.model.Project("Other team", "Same professor", java.util.Set.of(), 1);
        other.assignTeam("professor", java.util.Set.of("other-member"));
        projects.save(other);
        // Older data could offer the same slot on two projects.
        other.getOfferedSlots().add("MONDAY_9");
        availabilityService.saveTeamSlots("student", List.of("MONDAY_9"));
        availabilityService.saveTeamSlots("other-member", List.of("MONDAY_9"));
        var coordinator = user("coordinator").roles("COORDINATOR");
        String page = "/coordinator/presentations";
        mockMvc.perform(get(page).with(coordinator)).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("Select manually")));
        var professor = user("professor").roles("PROFESSOR");
        mockMvc.perform(get("/professor").with(professor))
                .andExpect(model().attribute("upcomingPresentations", 0L));
        mockMvc.perform(get("/coordinator/dashboard").with(coordinator))
                .andExpect(model().attribute("presentationsScheduled", 0L));
        mockMvc.perform(post(page + "/" + projectId).with(coordinator).with(csrf()).param("slot", "FRIDAY_15"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(post(page + "/" + projectId).with(coordinator).with(csrf()).param("slot", "MONDAY_9"))
                .andExpect(redirectedUrl(page));
        mockMvc.perform(get(page).with(coordinator)).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString(">Monday 9:00</td>")));
        mockMvc.perform(get("/professor").with(professor))
                .andExpect(model().attribute("upcomingPresentations", 1L));
        mockMvc.perform(get("/professor").with(user("other-professor").roles("PROFESSOR")))
                .andExpect(model().attribute("upcomingPresentations", 0L));
        mockMvc.perform(get("/professor").with(user("admin").roles("ADMIN", "PROFESSOR")))
                .andExpect(model().attribute("upcomingPresentations", 1L));
        mockMvc.perform(get("/coordinator/dashboard").with(coordinator))
                .andExpect(model().attribute("presentationsScheduled", 1L));
        assertThat(availabilityService.allowedSlots("other-member")).isEmpty();
        assertThatThrownBy(() -> availabilityService.schedule(other.getId(), "MONDAY_9"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> availabilityService.saveAvailability("professor", other.getId(), List.of("MONDAY_9")))
                .isInstanceOf(IllegalArgumentException.class);
        availabilityService.saveTeamSlots("student", List.of("FRIDAY_15"));
        mockMvc.perform(get(page).with(coordinator))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("Reschedule manually")));
        mockMvc.perform(post(page + "/" + projectId).with(coordinator).with(csrf()).param("slot", "FRIDAY_15"))
                .andExpect(redirectedUrl(page));
        assertThat(availabilityService.reservedSlots("professor")).containsExactly("FRIDAY_15");
        assertThat(availabilityService.allowedSlots("other-member")).containsExactly("MONDAY_9");
    }

    @Test
    void studentsCannotSubmitUntilTheirProfessorOffersAvailability() throws Exception {
        availabilityService.saveAvailability("professor", projectId, List.of());
        var student = user("student").roles("STUDENT");

        mockMvc.perform(get("/student/availability").with(student))
                .andExpect(status().isOk())
                .andExpect(model().attribute("allowedSlots", List.of()));
        mockMvc.perform(post("/student/availability").with(student).with(csrf()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/student/availability").with(student).with(csrf()).param("slots", "MONDAY_9"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void presentationsOnlyListProjectsWithAssignedStudents() throws Exception {
        var unassigned = new Project("Unassigned test project", "No team members", java.util.Set.of(), 1);
        unassigned.assignProfessor("professor");
        projects.save(unassigned);
        var coordinator = user("coordinator").roles("COORDINATOR");
        String page = "/coordinator/presentations";

        mockMvc.perform(get(page).with(coordinator))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("teammate")))
                .andExpect(content().string(containsString("Select manually")))
                .andExpect(content().string(not(containsString(unassigned.getTitle()))));
        mockMvc.perform(post(page + "/" + unassigned.getId()).with(coordinator).with(csrf())
                        .param("slot", "MONDAY_9"))
                .andExpect(flash().attribute("error", "Assign a student to this project before scheduling."));
    }

    @Test
    void adminCanChooseAndEditAvailabilityAcrossProfessors() throws Exception {
        var own = new Project("Admin project", "Owned by admin", java.util.Set.of(), 1);
        own.assignProfessor("admin");
        projects.save(own);
        availabilityService.saveTeamSlots("student", List.of("MONDAY_9"));
        availabilityService.schedule(projectId, "MONDAY_9");
        var admin = user("admin").roles("ADMIN", "PROFESSOR");
        String page = "/professor/availability";

        mockMvc.perform(get(page).with(admin).param("projectId", projectId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Admin project (admin)")))
                .andExpect(content().string(containsString("Team (professor)")))
                .andExpect(content().string(containsString("MONDAY 9:00 (booked)")));
        mockMvc.perform(post(page).with(admin).with(csrf()).param("projectId", projectId.toString())
                        .param("slots", "MONDAY_9"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(page).with(admin).with(csrf()).param("projectId", projectId.toString())
                        .param("slots", "TUESDAY_10"))
                .andExpect(redirectedUrl(page + "?projectId=" + projectId));
        assertThat(availabilityService.allowedSlots("student")).containsExactly("TUESDAY_10");

        mockMvc.perform(post(page).with(user("other-professor").roles("PROFESSOR")).with(csrf())
                        .param("projectId", projectId.toString()).param("slots", "WEDNESDAY_10"))
                .andExpect(status().isNotFound());
    }

    @Test
    void presentationRoomIsSavedAndCanBeFiltered() throws Exception {
        availabilityService.saveTeamSlots("student", List.of("MONDAY_9"));
        var coordinator = user("coordinator").roles("COORDINATOR");
        String page = "/coordinator/presentations";
        String projectUrl = page + "/" + projectId;

        mockMvc.perform(get(page).with(coordinator))
                .andExpect(content().string(containsString("Schedule a time first")));
        mockMvc.perform(post(projectUrl + "/room").with(coordinator).with(csrf()).param("room", "102"))
                .andExpect(flash().attribute("error", "Schedule a time before assigning a room."));
        assertThat(projects.findById(projectId).orElseThrow().getPresentationRoom()).isNull();

        mockMvc.perform(post(projectUrl).with(coordinator).with(csrf())
                        .param("slot", "MONDAY_9"))
                .andExpect(flash().attributeExists("success"));
        mockMvc.perform(post(projectUrl + "/room").with(coordinator).with(csrf()).param("room", "104"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(post(projectUrl + "/room").with(coordinator).with(csrf()).param("room", "102"))
                .andExpect(redirectedUrl(page))
                .andExpect(flash().attributeCount(0));

        Project project = projects.findById(projectId).orElseThrow();
        assertThat(project.getPresentationRoom()).isEqualTo(PresentationRoom.ROOM_102);
        mockMvc.perform(get(page).with(coordinator).param("room", "102"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(projectUrl + "/room")))
                .andExpect(content().string(containsString(">Monday 9:00</td>")));
        mockMvc.perform(get(page).with(coordinator).param("room", "101"))
                .andExpect(content().string(containsString("No projects match these filters.")));
        mockMvc.perform(get("/professor/availability").with(user("professor").roles("PROFESSOR"))
                        .param("projectId", projectId.toString()))
                .andExpect(content().string(containsString("MONDAY 9:00 (booked)")));
    }

    @Test
    void switchingProjectsSavesOffersAndBlocksThemOnlyForThatProfessor() throws Exception {
        var second = new Project("Second project", "Same supervisor", java.util.Set.of(), 1);
        second.assignProfessor("professor");
        projects.save(second);
        var third = new Project("Third project", "Different supervisor", java.util.Set.of(), 1);
        third.assignProfessor("another-professor");
        projects.save(third);
        var professor = user("professor").roles("PROFESSOR");
        String page = "/professor/availability";

        mockMvc.perform(post(page).with(professor).with(csrf())
                        .param("projectId", projectId.toString())
                        .param("nextProjectId", second.getId().toString())
                        .param("slots", "TUESDAY_10"))
                .andExpect(redirectedUrl(page + "?projectId=" + second.getId()));
        mockMvc.perform(get(page).with(professor).param("projectId", second.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TUESDAY 10:00 (offered to another project)")));
        mockMvc.perform(get(page).with(professor).param("projectId", projectId.toString()))
                .andExpect(model().attribute("selectedSlots", List.of("TUESDAY_10")));
        mockMvc.perform(post(page).with(professor).with(csrf())
                        .param("projectId", second.getId().toString()).param("slots", "TUESDAY_10"))
                .andExpect(status().isBadRequest());

        availabilityService.saveAvailability("another-professor", third.getId(), List.of("TUESDAY_10"));
        availabilityService.saveAvailability("professor", projectId, List.of());
        availabilityService.saveAvailability("professor", second.getId(), List.of("TUESDAY_10"));
        assertThat(availabilityService.getAvailability("professor", second.getId())).containsExactly("TUESDAY_10");
    }

    @Test
    void projectSelectionMustStayWithinProfessorHours() {
        availabilityService.saveTeamSlots("student", List.of("MONDAY_9", "FRIDAY_15"));
        assertThatThrownBy(() -> availabilityService.saveTeamSlots("teammate", List.of("MONDAY_10")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> availabilityService.saveTeamSlots("unassigned", List.of("MONDAY_9")))
                .isInstanceOf(IllegalArgumentException.class);
        availabilityService.saveAvailability("professor", projectId, List.of("FRIDAY_15"));
        assertThat(availabilityService.teamSlots("teammate")).containsExactly("FRIDAY_15");
    }

	@Test
	void submittingNoSlotsClearsAvailability() throws Exception {
		availabilityService.saveAvailability("professor", projectId, List.of("FRIDAY_15"));

		mockMvc.perform(post("/availability").with(user("professor").roles("PROFESSOR")).param("projectId", projectId.toString())
				.with(csrf()))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/availability?projectId=" + projectId));

		assertThat(availabilityService.getAvailability("professor", projectId)).isEmpty();
	}

	@Test
	void submittingInvalidSlotReturnsBadRequestAndKeepsExistingSlots() throws Exception {
		availabilityService.saveTeamSlots("student", List.of("MONDAY_9"));

		mockMvc.perform(post("/availability").with(user("student").roles("STUDENT"))
				.with(csrf()).param("slots", "MONDAY_9", "SATURDAY_9"))
				.andExpect(status().isBadRequest());

		assertThat(availabilityService.teamSlots("student")).containsExactly("MONDAY_9");
	}

	@Test
	void submittingWithoutCsrfTokenDoesNotChangeAvailability() throws Exception {
		availabilityService.saveTeamSlots("student", List.of("MONDAY_9"));

		mockMvc.perform(post("/availability").with(user("student").roles("STUDENT"))
				.param("slots", "MONDAY_9"))
				.andExpect(status().isForbidden());

		assertThat(availabilityService.teamSlots("student")).containsExactly("MONDAY_9");
	}

	@Test
	void updatingAnotherProjectOfTheSameProfessorPreservesTeamAvailability() {
        var second = new Project("Second", "Other team", java.util.Set.of(), 1);
        second.assignTeam("professor", java.util.Set.of());
        projects.save(second);
        availabilityService.saveAvailability("professor", second.getId(), List.of("TUESDAY_10"));
        assertThat(availabilityService.allowedSlots("student")).containsExactlyInAnyOrder("MONDAY_9", "FRIDAY_15", "THURSDAY_14");
        assertThat(availabilityService.getAvailability("professor", second.getId())).containsExactly("TUESDAY_10");
    }

	@Test
	void invalidSlotsLeaveExistingAvailabilityIntact() {
		availabilityService.saveAvailability("professor", projectId, List.of("WEDNESDAY_12"));
		for (String invalidSlot : List.of("SATURDAY_9", "MONDAY_16", "invalid")) {
			assertThatThrownBy(() -> availabilityService.saveAvailability("professor", projectId,
					List.of("MONDAY_9", invalidSlot))).isInstanceOf(IllegalArgumentException.class);
			assertThat(availabilityService.getAvailability("professor", projectId))
					.containsExactly("WEDNESDAY_12");
		}
	}

}
