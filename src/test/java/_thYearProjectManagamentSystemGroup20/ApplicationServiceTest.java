package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.Project;
import _thYearProjectManagamentSystemGroup20.model.ProjectStatus;
import _thYearProjectManagamentSystemGroup20.repository.ApplicationRepository;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.repository.StudentRepository;
import _thYearProjectManagamentSystemGroup20.repository.ProjectRepository;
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

// Unit tests: both repositories are Mockito mocks, so no database is needed
@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private AppUserRepository users;

    @Mock
    private StudentRepository students;

    @InjectMocks
    private ApplicationService service;

    private Project project(int capacity) {
        Project project = new Project("Drone Navigation", "Path planning", Set.of(), capacity);
        project.setId(1L);
        return project;
    }

    @Test
    void studentCanApplyToProjectWithSpace() {
        Project project = project(2);
        when(projectRepository.lockProject(1L)).thenReturn(Optional.of(project));
        when(applicationRepository.save(any(Application.class))).thenAnswer(call -> call.getArgument(0));

        Application application = service.apply("student", 1L);

        assertEquals("student", application.getStudentUsername());
        assertEquals(project, application.getProject());
    }

    @Test
    void studentCannotApplyTwice() {
        when(applicationRepository.existsByStudentUsernameAndProjectId("student", 1L)).thenReturn(true);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.apply("student", 1L));

        assertEquals("You have already applied to this project.", e.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void studentCannotApplyToFullProject() {
        Project project = project(2);
        when(projectRepository.lockProject(1L)).thenReturn(Optional.of(project));
        project.assignTeam("professor", Set.of("first", "second"));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.apply("student", 1L));

        assertEquals("This project is full.", e.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void studentCannotApplyToArchivedProject() {
        Project project = project(2);
        project.setStatus(ProjectStatus.ARCHIVED);
        when(projectRepository.lockProject(1L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class, () -> service.apply("student", 1L));
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void studentCannotApplyToMissingProject() {
        when(projectRepository.lockProject(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.apply("student", 99L));
    }

    @Test
    void spotsLeftNeverGoesBelowZero() {
        Project project = project(3);
        project.assignTeam("professor", Set.of("one", "two", "three", "four", "five"));

        assertEquals(0, service.spotsLeft(project));
    }
}