package _thYearProjectManagamentSystemGroup20;

import _thYearProjectManagamentSystemGroup20.model.AppUser;
import _thYearProjectManagamentSystemGroup20.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

// Integration tests: real app with the demo users loaded into H2 on startup
@SpringBootTest(classes = Application.class)
class UserLoginTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void demoUsersAreStoredInTheDatabase() {
        assertTrue(appUserRepository.findByUsername("student").isPresent());
        assertTrue(appUserRepository.findByUsername("professor").isPresent());
        assertTrue(appUserRepository.findByUsername("coordinator").isPresent());
        assertTrue(appUserRepository.findByUsername("admin").isPresent());
    }

    @Test
    void passwordsAreEncryptedNotPlainText() {
        AppUser student = appUserRepository.findByUsername("student").orElseThrow();

        assertNotEquals("student123", student.getPassword());
        assertTrue(passwordEncoder.matches("student123", student.getPassword()));
    }

    @Test
    void studentLoginIsLinkedToStudentRecord() {
        AppUser student = appUserRepository.findByUsername("student").orElseThrow();

        assertEquals("101200001", student.getStudentNumber());
    }

    @Test
    void eachDemoUserCanLogIn() throws Exception {
        mockMvc.perform(formLogin("/login").user("student").password("student123"))
                .andExpect(authenticated().withUsername("student"));
        mockMvc.perform(formLogin("/login").user("professor").password("professor123"))
                .andExpect(authenticated().withUsername("professor"));
        mockMvc.perform(formLogin("/login").user("coordinator").password("coordinator123"))
                .andExpect(authenticated().withUsername("coordinator"));
        mockMvc.perform(formLogin("/login").user("admin").password("group20demo"))
                .andExpect(authenticated().withUsername("admin"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mockMvc.perform(formLogin("/login").user("student").password("wrong"))
                .andExpect(unauthenticated());
    }
}