package _thYearProjectManagamentSystemGroup20.model;

// The kinds of users in the system, admin has all of them
public enum Role {
    STUDENT,
    PROFESSOR,
    COORDINATOR,
    ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}