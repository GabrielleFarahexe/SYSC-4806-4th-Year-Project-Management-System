package _thYearProjectManagamentSystemGroup20.config;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationSchemaUpgradeTest {

    @Test
    void upgradePreservesApplicationsAndAllowsDifferentProjectsForTheSameStudent() {
        var database = new EmbeddedDatabaseBuilder()
                .generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
        try {
            var jdbc = new JdbcTemplate(database);
            jdbc.execute("""
                    create table application (
                        student_username varchar(255) not null unique,
                        project_id bigint not null,
                        unique (student_username, project_id)
                    )
                    """);
            jdbc.update("insert into application values ('student', 1)");

            var upgrade = new ApplicationSchemaUpgrade(jdbc);
            upgrade.run(null);
            upgrade.run(null);

            jdbc.update("insert into application values ('student', 2)");
            assertThat(jdbc.queryForList("select project_id from application order by project_id", Long.class))
                    .containsExactly(1L, 2L);
            assertThatThrownBy(() -> jdbc.update("insert into application values ('student', 1)"))
                    .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            database.shutdown();
        }
    }
}
