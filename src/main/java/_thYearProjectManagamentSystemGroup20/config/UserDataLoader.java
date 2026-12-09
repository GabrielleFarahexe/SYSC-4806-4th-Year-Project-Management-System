package _thYearProjectManagamentSystemGroup20.config;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Configuration
public class UserDataLoader {

    // Demo logins, same usernames and passwords as the README
    @Bean
    CommandLineRunner loadUsers(AppUserRepository users, PasswordEncoder passwordEncoder) {
        return args -> {
            if (users.count() > 0) {
                return;
            }

            AppUser student = new AppUser("student", passwordEncoder.encode("student123"), Set.of(Role.STUDENT));
            student.setStudentNumber("101200001");

            users.saveAll(List.of(
                    student,
                    new AppUser("professor", passwordEncoder.encode("professor123"), Set.of(Role.PROFESSOR)),
                    new AppUser("coordinator", passwordEncoder.encode("coordinator123"), Set.of(Role.COORDINATOR)),
                    new AppUser("admin", passwordEncoder.encode("group20demo"), EnumSet.allOf(Role.class))));
        };
    }
}