package _thYearProjectManagamentSystemGroup20;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full-context tests; @Transactional rolls the database back after each test.
 * Spring Security is on the classpath, so every request runs as a logged-in
 * mock professor (@WithMockUser) and every POST carries a CSRF token
 * (.with(csrf())),
 * just like a real browser submitting the Thymeleaf form.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "prof", roles = "PROFESSOR")
class ProfessorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @BeforeEach
    void clearProjects() {
        applicationRepository.deleteAll();
        projectRepository.deleteAll();
    }

    // A project owned by the given professor
    private Project save(String title, int capacity, String owner) {
        Project project = new Project(title, "Description of " + title, Set.of(), capacity);
        project.setOwnerUsername(owner);
        return projectRepository.save(project);
    }

    @Test
    void dashboardShowsStatsAndRecentActivity() throws Exception {
        Project mine = new Project("Drone Swarm", "Coordinate drones",
                Set.of(Program.SOFTWARE_ENGINEERING), 3);
        mine.setOwnerUsername("prof");
        projectRepository.save(mine);
        Project deleted = new Project("Old Topic", "No longer offered", Set.of(), 2);
        deleted.setStatus(ProjectStatus.DELETED);
        deleted.setOwnerUsername("prof");
        projectRepository.save(deleted);
        save("Someone Else's Topic", 2, "other-prof");

        mockMvc.perform(get("/professor"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/dashboard"))
                .andExpect(model().attribute("totalProjects", 1L)) // deleted one not counted
                .andExpect(content().string(containsString("Drone Swarm")))
                .andExpect(content().string(not(containsString("Old Topic"))))
                .andExpect(content().string(not(containsString("Someone Else"))));
    }

    @Test
    void dashboardWithNoProjectsShowsEmptyMessage() throws Exception {
        mockMvc.perform(get("/professor"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalProjects", 0L))
                .andExpect(content().string(containsString("No activity yet")));
    }

    @Test
    void newProjectFormRendersAllFields() throws Exception {
        mockMvc.perform(get("/professor/projects/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/project-form"))
                .andExpect(model().attributeExists("project", "programs"))
                .andExpect(content().string(containsString("name=\"title\"")))
                .andExpect(content().string(containsString("name=\"description\"")))
                .andExpect(content().string(containsString("name=\"programRestrictions\"")))
                .andExpect(content().string(containsString("name=\"requiredStudents\"")))
                .andExpect(content().string(containsString("Software Engineering")));
    }

    @Test
    void validProjectIsSavedAndRedirectsToDashboard() throws Exception {
        mockMvc.perform(post("/professor/projects")
                .with(csrf())
                .param("title", "AI Tutor")
                .param("description", "An intelligent tutoring system")
                .param("programRestrictions", "SOFTWARE_ENGINEERING", "COMPUTER_SYSTEMS_ENGINEERING")
                .param("requiredStudents", "4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/professor"))
                .andExpect(flash().attributeExists("successMessage"));

        assertThat(projectRepository.findAll()).singleElement().satisfies(p -> {
            assertThat(p.getTitle()).isEqualTo("AI Tutor");
            assertThat(p.getRequiredStudents()).isEqualTo(4);
            assertThat(p.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
            assertThat(p.getCreatedAt()).isNotNull();
            assertThat(p.getOwnerUsername()).isEqualTo("prof");
            assertThat(p.getProgramRestrictions()).containsExactlyInAnyOrder(
                    Program.SOFTWARE_ENGINEERING, Program.COMPUTER_SYSTEMS_ENGINEERING);
        });
    }

    @Test
    void projectWithNoRestrictionsIsOpenToAll() throws Exception {
        mockMvc.perform(post("/professor/projects")
                .with(csrf())
                .param("title", "Open Topic")
                .param("description", "Anyone can apply")
                .param("requiredStudents", "2"))
                .andExpect(status().is3xxRedirection());

        assertThat(projectRepository.findAll()).singleElement()
                .satisfies(p -> assertThat(p.isOpenToAllPrograms()).isTrue());
    }

    @Test
    void invalidProjectReshowsFormWithErrors() throws Exception {
        mockMvc.perform(post("/professor/projects")
                .with(csrf())
                .param("title", "")
                .param("description", "")
                .param("requiredStudents", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/project-form"))
                .andExpect(model().attributeHasFieldErrors("project", "title", "description", "requiredStudents"))
                .andExpect(content().string(containsString("Title is required")));

        assertThat(projectRepository.count()).isZero();
    }

    // ----- Manage Projects -----

    @Test
    void myProjectsShowsOnlyMyProjectsInTheChosenTab() throws Exception {
        save("Drone Swarm", 3, "prof");
        Project archived = save("Old Scheduler", 3, "prof");
        archived.setStatus(ProjectStatus.ARCHIVED);
        projectRepository.save(archived);
        save("Someone Else's Topic", 2, "other-prof");

        mockMvc.perform(get("/professor/projects"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/projects"))
                .andExpect(content().string(containsString("Drone Swarm")))
                .andExpect(content().string(not(containsString("Old Scheduler"))))
                .andExpect(content().string(not(containsString("Someone Else"))));

        mockMvc.perform(get("/professor/projects").param("status", "ARCHIVED"))
                .andExpect(content().string(containsString("Old Scheduler")))
                .andExpect(content().string(containsString("Restore")));
    }

    @Test
    void editFormIsPrefilledAndPostsBackToTheProject() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");

        mockMvc.perform(get("/professor/projects/{id}/edit", project.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/project-form"))
                .andExpect(content().string(containsString("Edit Project")))
                .andExpect(content().string(containsString("value=\"Drone Swarm\"")))
                .andExpect(content().string(containsString("action=\"/professor/projects/" + project.getId() + "\"")));
    }

    @Test
    void editUpdatesOnlyEditableFields() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");

        mockMvc.perform(post("/professor/projects/{id}", project.getId()).with(csrf())
                        .param("title", "Drone Swarm v2")
                        .param("description", "Updated")
                        .param("programRestrictions", "SOFTWARE_ENGINEERING")
                        .param("requiredStudents", "5")
                        .param("status", "DELETED")
                        .param("ownerUsername", "someone-else"))
                .andExpect(redirectedUrl("/professor/projects?status=ACTIVE"))
                .andExpect(flash().attribute("successMessage", "Project \"Drone Swarm v2\" was updated."));

        Project updated = projectRepository.findById(project.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("Drone Swarm v2");
        assertThat(updated.getRequiredStudents()).isEqualTo(5);
        assertThat(updated.getProgramRestrictions()).containsExactly(Program.SOFTWARE_ENGINEERING);
        assertThat(updated.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        assertThat(updated.getOwnerUsername()).isEqualTo("prof");
    }

    @Test
    void editCannotDropCapacityBelowStudentsAlreadyApplied() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");
        applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application("s1", project));
        applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application("s2", project));

        mockMvc.perform(post("/professor/projects/{id}", project.getId()).with(csrf())
                        .param("title", "Drone Swarm")
                        .param("description", "Same")
                        .param("requiredStudents", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/project-form"))
                .andExpect(model().attributeHasFieldErrors("project", "requiredStudents"));

        assertThat(projectRepository.findById(project.getId()).orElseThrow().getRequiredStudents()).isEqualTo(3);
    }

    @Test
    void cannotEditAnotherProfessorsProject() throws Exception {
        Project theirs = save("Their Topic", 3, "other-prof");

        mockMvc.perform(get("/professor/projects/{id}/edit", theirs.getId()))
                .andExpect(redirectedUrl("/professor/projects"))
                .andExpect(flash().attribute("errorMessage", "Project not found."));

        mockMvc.perform(post("/professor/projects/{id}", theirs.getId()).with(csrf())
                        .param("title", "Hijacked")
                        .param("description", "x")
                        .param("requiredStudents", "3"))
                .andExpect(redirectedUrl("/professor/projects"));

        assertThat(projectRepository.findById(theirs.getId()).orElseThrow().getTitle()).isEqualTo("Their Topic");
    }

    @Test
    void archiveHidesProjectFromStudentsAndRestoreBringsItBack() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");

        mockMvc.perform(post("/professor/projects/{id}/archive", project.getId()).with(csrf()))
                .andExpect(redirectedUrl("/professor/projects?status=ACTIVE"));
        assertThat(projectRepository.findById(project.getId()).orElseThrow().getStatus())
                .isEqualTo(ProjectStatus.ARCHIVED);
        assertThat(projectRepository.findByStatusOrderByTitleAsc(ProjectStatus.ACTIVE)).isEmpty();

        mockMvc.perform(post("/professor/projects/{id}/restore", project.getId()).with(csrf()))
                .andExpect(redirectedUrl("/professor/projects?status=ARCHIVED"));
        assertThat(projectRepository.findById(project.getId()).orElseThrow().getStatus())
                .isEqualTo(ProjectStatus.ACTIVE);
    }

    @Test
    void deleteSoftDeletesAndReleasesStudents() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");
        var application = applicationRepository.save(
                new _thYearProjectManagamentSystemGroup20.model.Application("student", project));

        mockMvc.perform(post("/professor/projects/{id}/delete", project.getId()).with(csrf()))
                .andExpect(redirectedUrl("/professor/projects?status=ACTIVE"))
                .andExpect(flash().attribute("successMessage", "Project \"Drone Swarm\" was deleted."));

        assertThat(projectRepository.findById(project.getId()).orElseThrow().getStatus())
                .isEqualTo(ProjectStatus.DELETED);
        assertThat(applicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REJECTED);
    }

    // ----- Applications -----

    @Test
    void dashboardListsPendingApplicationsAndCountsThem() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");
        applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application("alice", project));
        applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application(
                "bob", save("Their Topic", 3, "other-prof")));

        mockMvc.perform(get("/professor"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalApplications", 1L))
                .andExpect(content().string(containsString("alice")))
                .andExpect(content().string(not(containsString("bob"))))
                .andExpect(content().string(containsString("Accept")));
    }

    @Test
    void adminCanApprovePendingApplicationsFromTheProfessorDashboard() throws Exception {
        Project otherProject = save("Drone Swarm", 3, "prof");
        Project adminProject = save("Admin Project", 3, "admin");
        adminProject.markAsDemoProject();
        var otherApplication = applicationRepository.save(
                new _thYearProjectManagamentSystemGroup20.model.Application("alice", otherProject));
        var adminApplication = applicationRepository.save(
                new _thYearProjectManagamentSystemGroup20.model.Application("bob", adminProject));
        var admin = user("admin").roles("ADMIN", "STUDENT", "PROFESSOR", "COORDINATOR");

        mockMvc.perform(get("/professor/applications").with(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("alice"))))
                .andExpect(content().string(containsString("bob")))
                .andExpect(content().string(containsString("/applications/" + adminApplication.getId() + "/accept")))
                .andExpect(content().string(not(containsString("/applications/" + otherApplication.getId() + "/accept"))));

        mockMvc.perform(get("/professor").with(admin))
                .andExpect(model().attribute("pendingApplications",
                        org.hamcrest.Matchers.contains(adminApplication)))
                .andExpect(content().string(not(containsString("/applications/" + otherApplication.getId() + "/accept"))));

        mockMvc.perform(post("/professor/applications/{id}/accept", otherApplication.getId())
                        .with(admin).with(csrf()).param("from", "dashboard"))
                .andExpect(flash().attribute("errorMessage", "Application not found."));
        mockMvc.perform(post("/professor/applications/{id}/accept", adminApplication.getId())
                        .with(admin).with(csrf()).param("from", "dashboard"))
                .andExpect(redirectedUrl("/professor"))
                .andExpect(flash().attribute("successMessage", "bob was accepted to Admin Project."));
        assertThat(applicationRepository.findById(adminApplication.getId()).orElseThrow().isAccepted()).isTrue();
        mockMvc.perform(get("/professor").with(admin))
                .andExpect(model().attribute("pendingApplications", org.hamcrest.Matchers.empty()));

        mockMvc.perform(get("/professor/applications"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("alice")))
                .andExpect(content().string(not(containsString("bob"))));
    }

    @Test
    void professorAcceptsAndRejectsApplications() throws Exception {
        Project project = save("Drone Swarm", 3, "prof");
        var alice = applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application("alice", project));
        var bob = applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application("bob", project));

        mockMvc.perform(post("/professor/applications/{id}/accept", alice.getId()).with(csrf()))
                .andExpect(redirectedUrl("/professor/applications"))
                .andExpect(flash().attribute("successMessage", "alice was accepted to Drone Swarm."));
        mockMvc.perform(post("/professor/applications/{id}/reject", bob.getId()).with(csrf())
                        .param("from", "dashboard"))
                .andExpect(redirectedUrl("/professor"));

        assertThat(applicationRepository.findById(alice.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(applicationRepository.findById(bob.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REJECTED);

        mockMvc.perform(get("/professor/applications"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Accepted")))
                .andExpect(content().string(containsString("Rejected")));
    }

    @Test
    void cannotDecideOnAnotherProfessorsApplication() throws Exception {
        var application = applicationRepository.save(new _thYearProjectManagamentSystemGroup20.model.Application(
                "alice", save("Their Topic", 3, "other-prof")));

        mockMvc.perform(post("/professor/applications/{id}/accept", application.getId()).with(csrf()))
                .andExpect(flash().attribute("errorMessage", "Application not found."));

        assertThat(applicationRepository.findById(application.getId()).orElseThrow().isPending()).isTrue();
    }
}
