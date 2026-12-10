package _thYearProjectManagamentSystemGroup20.config;

import _thYearProjectManagamentSystemGroup20.model.Program;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Set;

@Configuration
public class SampleDataLoader {

        // The demo professor login from UserDataLoader owns the sample projects
        static final String DEMO_PROFESSOR = "professor";

        @Bean
        CommandLineRunner loadSampleData(ProjectRepository repository, ApplicationService applications) {
                return args -> {
                        if (repository.count() > 0) {
                                assignUnownedProjects(repository);
                        } else {
                                loadRegularProjects(repository);
                        }

                        applications.separateLegacyDemoApplication();
                        if (repository.countByDemoProjectAndStatus(true, ProjectStatus.ACTIVE) == 0) {
                                Project demo = new Project("Demo Presentation Project",
                                                "Practice applying and scheduling a presentation with the demo account.",
                                                Set.of(), 1);
                                demo.setOwnerUsername(Project.DEMO_OWNER);
                                demo.markAsDemoProject();
                                repository.save(demo);
                        }
                };
        }

        private static void loadRegularProjects(ProjectRepository repository) {
                repository.save(new Project("Smart Campus Parking Tracker",
                                "IoT sensors and a web dashboard showing live parking availability on campus.",
                                Set.of(Program.COMPUTER_SYSTEMS_ENGINEERING, Program.ELECTRICAL_ENGINEERING),
                                4));
                repository.save(new Project("ML-Based Code Review Assistant",
                                "A model that flags common bugs in student pull requests.",
                                Set.of(Program.SOFTWARE_ENGINEERING, Program.COMPUTER_SYSTEMS_ENGINEERING), 3));
                repository.save(new Project("Autonomous Drone Navigation",
                                "Obstacle avoidance and path planning for an indoor quadcopter.",
                                Set.of(), 5)); // empty = open to all programs
                repository.save(new Project("Accessible Transit Mobile App",
                                "An OC Transpo app focused on screen-reader support.",
                                Set.of(Program.SOFTWARE_ENGINEERING), 4));
                repository.save(new Project("Low-Power Wearable Health Monitor",
                                "A wrist-worn device that tracks heart rate for a week on one charge.",
                                Set.of(Program.ELECTRICAL_ENGINEERING), 3));

                Project archived = new Project("Legacy Course Scheduler",
                                "Old topic that students should not see.", Set.of(), 3);
                archived.setStatus(ProjectStatus.ARCHIVED);
                repository.save(archived);

                assignUnownedProjects(repository);
        }

        // Projects saved before projects had an owner (and the samples above) go to
        // the demo professor, so they show up on a professor dashboard
        private static void assignUnownedProjects(ProjectRepository repository) {
                List<Project> unowned = repository.findByOwnerUsernameIsNull();
                unowned.forEach(project -> project.setOwnerUsername(DEMO_PROFESSOR));
                repository.saveAll(unowned);
        }

}
