package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.ApplicationStatus;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.model.Student;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import _thYearProjectManagamentSystemGroup20.service.ApplicationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Unit tests: all repositories are Mockito mocks, so no database is needed
@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private StudentRepository studentRepository;

    @InjectMocks
    private ApplicationService service;

    private Project project(int capacity) {
        Project project = new Project("Drone Navigation", "Path planning", Set.of(), capacity);
        project.setId(1L);
        project.setOwnerUsername("prof");
        return project;
    }

    @Test
    void studentCanApplyToProjectWithSpace() {
        Project project = project(2);
        when(applicationRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(applicationRepository.countByProjectAndStatusNot(project, ApplicationStatus.REJECTED)).thenReturn(1L);
        when(applicationRepository.save(any(Application.class))).thenAnswer(call -> call.getArgument(0));

        Application application = service.apply("student", 1L, false);

        assertEquals("student", application.getStudentUsername());
        assertEquals(project, application.getProject());
    }

    @Test
    void studentCannotApplyTwice() {
        when(applicationRepository.findByStudentUsername("student"))
                .thenReturn(Optional.of(new Application("student", project(2))));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.apply("student", 1L, false));

        assertEquals("You have already applied to a project.", e.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void studentCannotApplyToFullProject() {
        Project project = project(2);
        when(applicationRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
        when(applicationRepository.countByProjectAndStatusNot(project, ApplicationStatus.REJECTED)).thenReturn(2L);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.apply("student", 1L, false));

        assertEquals("This project is full.", e.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void studentCannotApplyToArchivedProject() {
        Project project = project(2);
        project.setStatus(ProjectStatus.ARCHIVED);
        when(applicationRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class, () -> service.apply("student", 1L, false));
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void studentCannotApplyToMissingProject() {
        when(applicationRepository.findByStudentUsername("student")).thenReturn(Optional.empty());
        when(projectRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.apply("student", 99L, false));
    }

    @Test
    void spotsLeftNeverGoesBelowZero() {
        Project project = project(3);
        when(applicationRepository.countByProjectAndStatusNot(project, ApplicationStatus.REJECTED)).thenReturn(5L);

        assertEquals(0, service.spotsLeft(project));
    }

    // ----- Rejected students can try again -----

    @Test
    void rejectedStudentCanApplyToAnotherProject() {
        Application rejected = new Application("student", project(2));
        rejected.setStatus(ApplicationStatus.REJECTED);
        Project other = new Project("Transit App", "Accessible transit", Set.of(), 3);
        other.setId(2L);
        when(applicationRepository.findByStudentUsername("student")).thenReturn(Optional.of(rejected));
        when(projectRepository.findById(2L)).thenReturn(Optional.of(other));
        when(applicationRepository.save(any(Application.class))).thenAnswer(call -> call.getArgument(0));

        Application application = service.apply("student", 2L, false);

        assertEquals(other, application.getProject());
        assertTrue(application.isPending());
        verify(applicationRepository).delete(rejected);
    }

    @Test
    void rejectedStudentCannotReapplyToSameProject() {
        Project project = project(2);
        Application rejected = new Application("student", project);
        rejected.setStatus(ApplicationStatus.REJECTED);
        when(applicationRepository.findByStudentUsername("student")).thenReturn(Optional.of(rejected));
        when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

        assertThrows(IllegalStateException.class, () -> service.apply("student", 1L, false));
        verify(applicationRepository, never()).delete(any());
        verify(applicationRepository, never()).save(any());
    }

    // ----- Professor decisions -----

    @Test
    void professorAcceptsPendingApplicationAndStudentIsAssigned() {
        Application application = new Application("student", project(2));
        AppUser user = new AppUser("student", "pw", Set.of(Role.STUDENT));
        user.setStudentNumber("101200001");
        Student student = new Student("101200001", "Maya", "maya@example.com", "Software Engineering", false);
        when(projectRepository.findByApplicationIdForUpdate(5L)).thenReturn(Optional.of(application.getProject()));
        when(applicationRepository.findById(5L)).thenReturn(Optional.of(application));
        when(appUserRepository.findByUsername("student")).thenReturn(Optional.of(user));
        when(studentRepository.findByStudentNumber("101200001")).thenReturn(Optional.of(student));
        when(applicationRepository.save(any(Application.class))).thenAnswer(call -> call.getArgument(0));

        service.accept(5L, "prof", false);

        assertEquals(ApplicationStatus.ACCEPTED, application.getStatus());
        assertTrue(student.isAssigned());
    }

    @Test
    void professorRejectsPendingApplication() {
        Application application = new Application("student", project(2));
        when(projectRepository.findByApplicationIdForUpdate(5L)).thenReturn(Optional.of(application.getProject()));
        when(applicationRepository.findById(5L)).thenReturn(Optional.of(application));
        when(applicationRepository.save(any(Application.class))).thenAnswer(call -> call.getArgument(0));

        service.reject(5L, "prof", false);

        assertEquals(ApplicationStatus.REJECTED, application.getStatus());
    }

    @Test
    void professorCannotDecideOnAnotherProfessorsApplication() {
        when(projectRepository.findByApplicationIdForUpdate(5L)).thenReturn(Optional.of(project(2)));

        assertThrows(IllegalArgumentException.class, () -> service.accept(5L, "someone-else", false));
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void decidedApplicationCannotBeChanged() {
        Application application = new Application("student", project(2));
        application.setStatus(ApplicationStatus.ACCEPTED);
        when(projectRepository.findByApplicationIdForUpdate(5L)).thenReturn(Optional.of(application.getProject()));
        when(applicationRepository.findById(5L)).thenReturn(Optional.of(application));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.reject(5L, "prof", false));

        assertEquals("This application was already accepted.", e.getMessage());
        assertEquals(ApplicationStatus.ACCEPTED, application.getStatus());
    }
}
