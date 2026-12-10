package _thYearProjectManagamentSystemGroup20.Availability;
import _thYearProjectManagamentSystemGroup20.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AvailabilityRepo extends JpaRepository<Availability, Long> {
    List<Availability> findAllByUsernameAndProjectIsNull(String username);

    void deleteAllByUsernameAndProjectIsNull(String username);

    List<Availability> findAllByUsernameAndProjectAndProfessor(String username, Project project, boolean professor);

    void deleteAllByUsernameAndProjectAndProfessor(String username, Project project, boolean professor);
}
