package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.model.Role;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import _thYearProjectManagamentSystemGroup20.service.DatabaseUserDetailsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

// Unit tests: the repository is a Mockito mock, so no database is needed
@ExtendWith(MockitoExtension.class)
class DatabaseUserDetailsServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @InjectMocks
    private DatabaseUserDetailsService service;

    @Test
    void loadsUserWithPasswordAndRoles() {
        AppUser user = new AppUser("professor", "{bcrypt}hash", Set.of(Role.PROFESSOR));
        when(appUserRepository.findByUsername("professor")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("professor");

        assertEquals("professor", details.getUsername());
        assertEquals("{bcrypt}hash", details.getPassword());
        assertEquals(Set.of("ROLE_PROFESSOR"),
                details.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet()));
    }

    @Test
    void unknownUsernameThrows() {
        when(appUserRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("nobody"));
    }
}