package _thYearProjectManagamentSystemGroup20.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class ApplicationSchemaUpgrade implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    ApplicationSchemaUpgrade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Hibernate adds the new composite constraint but leaves the old student-only constraint.
        var legacyConstraints = jdbc.query("""
                select tc.table_schema, tc.table_name, tc.constraint_name
                from information_schema.table_constraints tc
                join information_schema.key_column_usage kcu
                  on tc.constraint_catalog = kcu.constraint_catalog
                 and tc.constraint_schema = kcu.constraint_schema
                 and tc.constraint_name = kcu.constraint_name
                 and tc.table_name = kcu.table_name
                where tc.table_schema = current_schema
                  and lower(tc.table_name) = 'application'
                  and tc.constraint_type = 'UNIQUE'
                group by tc.table_schema, tc.table_name, tc.constraint_name
                having count(*) = 1 and lower(min(kcu.column_name)) = 'student_username'
                """, (row, index) -> new LegacyConstraint(
                        row.getString("table_schema"), row.getString("table_name"), row.getString("constraint_name")));

        for (var constraint : legacyConstraints) {
            jdbc.execute("alter table " + identifier(constraint.schema()) + "." + identifier(constraint.table())
                    + " drop constraint if exists " + identifier(constraint.name()));
        }
    }

    private static String identifier(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private record LegacyConstraint(String schema, String table, String name) {}
}
