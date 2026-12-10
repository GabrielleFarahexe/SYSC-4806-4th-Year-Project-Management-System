package _thYearProjectManagamentSystemGroup20.model;

/*
 * Where a student's application stands.
 *
 * Every application starts as PENDING when the student applies. The professor
 * who owns the project then accepts or rejects it, and that decision is final.
 *
 * A pending or accepted application holds one of the project's spots. A
 * rejected one gives its spot back, and the student is free to apply to a
 * different project. When a professor deletes a project, all of its
 * applications are marked REJECTED so those students are released.
 */
public enum ApplicationStatus {
    PENDING, ACCEPTED, REJECTED
}
