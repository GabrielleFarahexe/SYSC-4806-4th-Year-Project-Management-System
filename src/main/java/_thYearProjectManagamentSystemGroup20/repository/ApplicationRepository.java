package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.util.List;

@RepositoryRestResource(exported = false)
public interface ApplicationRepository extends JpaRepository<Application, Long> {

    List<Application> findByStudentUsernameOrderByAppliedAtDesc(String studentUsername);

    List<Application> findAllByOrderByAppliedAtDesc();

    List<Application> findByProjectProfessorUsernameOrderByAppliedAtDesc(String professorUsername);

    @Query("""
            select count(a) from Application a
            where (a.status = :pending or a.status is null)
              and (:professor is null or a.project.professorUsername = :professor)
            """)
    long countPending(String professor, Application.Status pending);

    boolean existsByStudentUsernameAndProjectId(String studentUsername, Long projectId);

    boolean existsByStudentUsernameAndProjectIdAndStatus(
            String studentUsername, Long projectId, Application.Status status);

    boolean existsByStudentUsername(String studentUsername);
}
