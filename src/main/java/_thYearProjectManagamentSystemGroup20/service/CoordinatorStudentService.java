package _thYearProjectManagamentSystemGroup20.service;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CoordinatorStudentService {
    // Hide records inserted by the retired startup fixtures on existing databases.
    private static final Set<String> SAMPLE_CONTACTS = Set.of(
            "Maya Chen|maya.chen@example.com", "Noah Patel|noah.patel@example.com",
            "Sofia Martin|sofia.martin@example.com", "Alice Smith|alice@cmail.carleton.ca",
            "Bob Jones|bob@cmail.carleton.ca", "Charlie Lee|charlie@cmail.carleton.ca",
            "Demo Student|demo.student@cmail.carleton.ca");

    public record StudentRow(Long id, String name, String program, boolean assigned, String projectTitle) {}

    private final StudentRepository students;
    private final AppUserRepository users;
    private final ApplicationRepository applications;

    public CoordinatorStudentService(StudentRepository students, AppUserRepository users,
                                     ApplicationRepository applications) {
        this.students = students;
        this.users = users;
        this.applications = applications;
    }

    @Transactional(readOnly = true)
    public List<StudentRow> listStudents(boolean demo, String username) {
        Map<String, String> projectByUsername = new HashMap<>();
        for (Application application : applications.findByStatusAndProjectDemoProjectAndProjectStatusNot(
                ApplicationStatus.ACCEPTED, demo, ProjectStatus.DELETED)) {
            projectByUsername.put(application.getStudentUsername(), application.getProject().getTitle());
        }

        if (demo) {
            return users.findByUsername(username).filter(user -> user.getRoles().contains(Role.STUDENT))
                    .map(user -> accountRow(user, projectByUsername)).stream().toList();
        }

        Map<String, AppUser> accountByNumber = new HashMap<>();
        List<AppUser> accounts = users.findByRole(Role.STUDENT).stream()
                .filter(user -> !user.getRoles().contains(Role.ADMIN)).toList();
        for (AppUser account : accounts) {
            if (account.getStudentNumber() != null) {
                accountByNumber.put(account.getStudentNumber(), account);
            }
        }

        List<StudentRow> roster = new ArrayList<>();
        Set<String> profiledAccounts = new HashSet<>();
        for (Student student : students.findAll()) {
            if (isSample(student)) {
                continue;
            }
            AppUser account = accountByNumber.get(student.getStudentNumber());
            String title = account == null ? null : projectByUsername.get(account.getUsername());
            if (account != null) {
                profiledAccounts.add(account.getUsername());
            }
            roster.add(new StudentRow(student.getId(), student.getName(), student.getProgram(),
                    student.isAssigned() || title != null, title));
        }
        accounts.stream().filter(account -> !profiledAccounts.contains(account.getUsername()))
                .map(account -> accountRow(account, projectByUsername)).forEach(roster::add);
        roster.sort(Comparator.comparing(StudentRow::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return roster;
    }

    private StudentRow accountRow(AppUser account, Map<String, String> projectByUsername) {
        String title = projectByUsername.get(account.getUsername());
        return new StudentRow(null, account.getUsername(), null, title != null, title);
    }

    public boolean isSample(Student student) {
        return SAMPLE_CONTACTS.contains(student.getName() + "|" + student.getEmail());
    }
}
