package _thYearProjectManagamentSystemGroup20.repository;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    @Query("select u from AppUser u where :role member of u.roles order by u.username")
    List<AppUser> findByRole(Role role);

    // Used at login to find the account
    Optional<AppUser> findByUsername(String username);
}