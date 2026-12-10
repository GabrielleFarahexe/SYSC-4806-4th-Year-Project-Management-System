package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.Application;
import _thYearProjectManagamentSystemGroup20.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    //The project this student applied to, if any.
    Optional<Application> findByStudentUsername(String studentUsername);

    boolean existsByStudentUsername(String studentUsername);

    // How many students applied to a project, to check if it's full.
    long countByProject(Project project);
}