package _thYearProjectManagamentSystemGroup20;

import jakarta.persistence.EntityManager;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import _thYearProjectManagamentSystemGroup20.Availability.AvailabilityService;

import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;

import java.util.Set;
import java.util.List;
import java.time.DayOfWeek;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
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

	@Autowired
	private ProjectRepository projects;

	@Autowired
	private ApplicationRepository applications;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private ApplicationService applicationService;

	private MockMvc mockMvc;
	private Project project;

	private void acceptStudent(String username) {
		var application = new _thYearProjectManagamentSystemGroup20.model.Application(username, project);
		application.setStatus(ApplicationStatus.ACCEPTED);
		applications.save(application);
	}

	private void createProjectWithStudent() {
		project = new Project("Presentation project", "Description", Set.of(), 2);
		project.setOwnerUsername("professor");
		project = projects.save(project);
		acceptStudent("student");
	}

	@BeforeEach
	void setUp() {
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
	void coordinatorSchedulesOnlyASlotSharedByTheProfessorAndEveryAcceptedStudent() throws Exception {
		createProjectWithStudent();
		acceptStudent("second-student");
		String id = project.getId().toString();
		var student = user("student").roles("STUDENT");
		var professor = user("professor").roles("PROFESSOR");
		var coordinator = user("coordinator").roles("COORDINATOR");

		// Legacy availability cannot unlock a specific project.
		availabilityService.saveAvailability("professor", List.of("MONDAY_9"));
		mockMvc.perform(get("/student/availability").with(student))
				.andExpect(model().attribute("enabled", false))
				.andExpect(content().string(containsString("disabled=\"disabled\"")));
		mockMvc.perform(post("/availability").with(student).with(csrf())
						.param("projectId", id).param("slots", "MONDAY_9"))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/professor/availability").with(user("other-professor").roles("PROFESSOR"))
						.with(csrf()).param("projectId", id).param("slots", "MONDAY_9"))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/professor/availability").with(professor).with(csrf())
						.param("projectId", id).param("slots", "MONDAY_9", "MONDAY_10"))
				.andExpect(redirectedUrl("/professor/availability?projectId=" + id));
		mockMvc.perform(get("/student/availability").with(student))
				.andExpect(model().attribute("enabled", true))
				.andExpect(content().string(matchesPattern("(?s).*<input(?=[^>]*value=\"TUESDAY_9\")(?=[^>]*disabled=\"disabled\")[^>]*>.*")))
				.andExpect(content().string(not(matchesPattern("(?s).*<input(?=[^>]*value=\"MONDAY_9\")(?=[^>]*disabled=\"disabled\")[^>]*>.*"))));
		mockMvc.perform(post("/student/availability").with(student).with(csrf())
						.param("projectId", id).param("slots", "MONDAY_9", "MONDAY_10"))
				.andExpect(status().isFound());
		mockMvc.perform(post("/student/availability").with(student).with(csrf())
						.param("projectId", id).param("slots", "TUESDAY_9"))
				.andExpect(status().isBadRequest());
		assertThat(availabilityService.getAvailability("student", project, false))
				.containsExactlyInAnyOrder("MONDAY_9", "MONDAY_10");
		mockMvc.perform(get("/coordinator/presentations").with(coordinator))
				.andExpect(content().string(containsString("Waiting for student availability")));
		mockMvc.perform(post("/student/availability").with(user("second-student").roles("STUDENT")).with(csrf())
						.param("projectId", id).param("slots", "MONDAY_9"))
				.andExpect(status().isFound());
		mockMvc.perform(get("/coordinator/presentations").with(coordinator).param("projectId", id))
				.andExpect(content().string(containsString("Project name")))
				.andExpect(content().string(containsString("<dialog id=\"slot-picker\"")))
				.andExpect(content().string(containsString("slotPicker.showModal()")))
				.andExpect(content().string(containsString("class=\"availability-grid\"")))
				.andExpect(content().string(containsString("type=\"radio\"")))
				.andExpect(content().string(not(containsString("type=\"date\""))))
				.andExpect(content().string(matchesPattern("(?s).*<input(?=[^>]*value=\"MONDAY_10\")(?=[^>]*disabled=\"disabled\")[^>]*>.*")));

		String booking = "/coordinator/presentations/" + id;
		mockMvc.perform(post(booking).with(student).with(csrf()).param("slot", "MONDAY_9"))
				.andExpect(status().isForbidden());
		mockMvc.perform(post(booking).with(coordinator).with(csrf()).param("slot", "MONDAY_10"))
				.andExpect(flash().attributeExists("error"));
		mockMvc.perform(post(booking).with(coordinator).with(csrf()).param("slot", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));
		entityManager.flush();
		entityManager.clear();
		assertThat(projects.findById(project.getId()).orElseThrow().getPresentationSlot())
				.isEqualTo("MONDAY_9");
		mockMvc.perform(post(booking).with(coordinator).with(csrf()).param("slot", "MONDAY_9"))
				.andExpect(flash().attributeExists("error"));
		mockMvc.perform(get("/student/availability").with(student))
				.andExpect(content().string(containsString("Presentation scheduled for Monday")));
		mockMvc.perform(get("/professor/availability").with(professor).param("projectId", id))
				.andExpect(content().string(containsString("aria-label=\"MONDAY 9:00 (booked)\"")))
				.andExpect(content().string(containsString("class=\"slot-booked\">Booked</span>")));
		mockMvc.perform(post("/student/availability").with(student).with(csrf()).param("projectId", id))
				.andExpect(status().isForbidden());
	}

	@Test
	void professorAvailabilityIsScopedToEachProjectAndBookingsCannotOverlap() throws Exception {
		createProjectWithStudent();
		String firstId = project.getId().toString();
		Project second = new Project("Another project", "Description", Set.of(), 1);
		second.setOwnerUsername("professor");
		second = projects.save(second);
		project = second;
		acceptStudent("other-student");
		String secondId = second.getId().toString();

		var professor = user("professor").roles("PROFESSOR");
		var otherStudent = user("other-student").roles("STUDENT");
		var coordinator = user("coordinator").roles("COORDINATOR");
		mockMvc.perform(post("/professor/availability").with(professor).with(csrf())
						.param("projectId", firstId).param("slots", "MONDAY_9"))
				.andExpect(status().isFound());
		mockMvc.perform(get("/student/availability").with(otherStudent))
				.andExpect(model().attribute("enabled", false));
		mockMvc.perform(get("/professor/availability").with(professor).param("projectId", firstId))
				.andExpect(content().string(containsString("Another project")));

		mockMvc.perform(post("/professor/availability").with(professor).with(csrf())
						.param("projectId", secondId).param("slots", "MONDAY_9", "MONDAY_10"))
				.andExpect(status().isFound());
		mockMvc.perform(post("/student/availability").with(user("student").roles("STUDENT")).with(csrf())
						.param("projectId", firstId).param("slots", "MONDAY_9"))
				.andExpect(status().isFound());
		mockMvc.perform(post("/student/availability").with(otherStudent).with(csrf())
						.param("projectId", secondId).param("slots", "MONDAY_9", "MONDAY_10"))
				.andExpect(status().isFound());

		mockMvc.perform(post("/coordinator/presentations/" + firstId).with(coordinator).with(csrf())
						.param("slot", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));
		mockMvc.perform(get("/professor/availability").with(professor).param("projectId", secondId))
				.andExpect(content().string(matchesPattern("(?s).*<input(?=[^>]*value=\"MONDAY_9\")(?=[^>]*disabled=\"disabled\")[^>]*>.*")))
				.andExpect(content().string(containsString("class=\"slot-booked\">Booked</span>")));
		mockMvc.perform(post("/professor/availability").with(professor).with(csrf())
						.param("projectId", secondId).param("slots", "MONDAY_9"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(get("/coordinator/presentations").with(coordinator).param("projectId", secondId))
				.andExpect(content().string(matchesPattern("(?s).*<input(?=[^>]*value=\"MONDAY_9\")(?=[^>]*disabled=\"disabled\")[^>]*>.*")));
		mockMvc.perform(post("/coordinator/presentations/" + secondId).with(coordinator).with(csrf())
						.param("slot", "MONDAY_9"))
				.andExpect(flash().attribute("error", "The professor already has a presentation in that slot."));
		mockMvc.perform(post("/coordinator/presentations/" + secondId).with(coordinator).with(csrf())
						.param("slot", "MONDAY_10"))
				.andExpect(flash().attributeExists("success"));
	}

	@Test
	void adminCanCompleteSchedulingBySwitchingBetweenRoles() throws Exception {
		Project demo = new Project("Admin demo project", "Description", Set.of(), 1);
		demo.setOwnerUsername(Project.DEMO_OWNER);
		demo.markAsDemoProject();
		demo = projects.save(demo);
		String id = demo.getId().toString();
		var admin = user("admin").roles("ADMIN", "STUDENT", "PROFESSOR", "COORDINATOR");

		mockMvc.perform(post("/student/projects/{id}/apply", id).with(admin).with(csrf()))
				.andExpect(flash().attributeExists("success"));
		Long applicationId = applications.findByStudentUsername("admin").orElseThrow().getId();
		mockMvc.perform(post("/professor/applications/{id}/accept", applicationId).with(admin).with(csrf()))
				.andExpect(flash().attributeExists("successMessage"));

		mockMvc.perform(get("/professor/availability").with(admin).param("projectId", id))
				.andExpect(model().attribute("enabled", true))
				.andExpect(content().string(containsString("Professor availability for admin")));
		mockMvc.perform(post("/professor/availability").with(admin).with(csrf())
						.param("projectId", id).param("slots", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));
		assertThat(availabilityService.getAvailability("admin", demo, true)).containsExactly("MONDAY_9");
		mockMvc.perform(get("/professor/availability").with(user("professor").roles("PROFESSOR")).param("projectId", id))
				.andExpect(status().isNotFound());

		mockMvc.perform(get("/student/availability").with(admin))
				.andExpect(model().attribute("enabled", true))
				.andExpect(model().attribute("selectedSlots", List.of()));
		mockMvc.perform(post("/student/availability").with(admin).with(csrf())
						.param("projectId", id).param("slots", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));
		mockMvc.perform(post("/coordinator/presentations/{id}", id).with(admin).with(csrf()).param("slot", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));

		createProjectWithStudent();
		String regularId = project.getId().toString();
		var student = user("student").roles("STUDENT");
		var professor = user("professor").roles("PROFESSOR");
		var coordinator = user("coordinator").roles("COORDINATOR");
		mockMvc.perform(get("/student/projects").with(student))
				.andExpect(content().string(not(containsString("Admin demo project"))));
		mockMvc.perform(get("/coordinator/presentations").with(coordinator))
				.andExpect(content().string(not(containsString("Admin demo project"))));
		mockMvc.perform(get("/coordinator/presentations").with(admin))
				.andExpect(content().string(not(containsString("Presentation project"))));
		mockMvc.perform(post("/coordinator/presentations/{id}", regularId).with(admin).with(csrf())
						.param("slot", "MONDAY_9"))
				.andExpect(status().isNotFound());
		mockMvc.perform(post("/professor/availability").with(professor).with(csrf())
						.param("projectId", regularId).param("slots", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));
		mockMvc.perform(post("/student/availability").with(student).with(csrf())
						.param("projectId", regularId).param("slots", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));
		mockMvc.perform(post("/coordinator/presentations/{id}", regularId).with(coordinator).with(csrf())
						.param("slot", "MONDAY_9"))
				.andExpect(flash().attributeExists("success"));

	}

	@Test
	void legacyBookingWithOnlyTheDemoStudentMovesOutOfTheRegularSchedule() {
		Project original = new Project("Previously shared project", "Description", Set.of(), 1);
		original.setOwnerUsername("professor");
		original.assignPresentationSlot("MONDAY_9");
		project = projects.save(original);
		acceptStudent("admin");

		applicationService.separateLegacyDemoApplication();

		var migrated = applications.findByStudentUsername("admin").orElseThrow();
		assertThat(migrated.getProject().isDemoProject()).isTrue();
		assertThat(migrated.getProject().getPresentationSlot()).isEqualTo("MONDAY_9");
		assertThat(original.getPresentationSlot()).isNull();
	}

	@Test
	void availabilityCanBeReplacedAndClearedWithoutChangingAnotherUser() {
		availabilityService.saveAvailability("student", List.of("MONDAY_9", "MONDAY_10", "MONDAY_9"));
		availabilityService.saveAvailability("professor", List.of("FRIDAY_15"));
		assertThat(availabilityService.getAvailability("student"))
				.containsExactlyInAnyOrder("MONDAY_9", "MONDAY_10");

		availabilityService.saveAvailability("student", List.of("TUESDAY_11"));
		assertThat(availabilityService.getAvailability("student")).containsExactly("TUESDAY_11");
		availabilityService.saveAvailability("student", List.of());
		assertThat(availabilityService.getAvailability("student")).isEmpty();
		assertThat(availabilityService.getAvailability("professor")).containsExactly("FRIDAY_15");
	}

	@Test
	void invalidSlotsLeaveExistingAvailabilityIntact() {
		availabilityService.saveAvailability("validation-user", List.of("WEDNESDAY_12"));
		for (String invalidSlot : List.of("SATURDAY_9", "MONDAY_16", "invalid")) {
			assertThatThrownBy(() -> availabilityService.saveAvailability("validation-user",
					List.of("MONDAY_9", invalidSlot))).isInstanceOf(IllegalArgumentException.class);
			assertThat(availabilityService.getAvailability("validation-user"))
					.containsExactly("WEDNESDAY_12");
		}
	}

}
