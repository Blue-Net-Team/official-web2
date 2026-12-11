package com.bluenet.web.infrastructure.migration;

import com.bluenet.web.testsupport.MigrationSql;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exports deterministic Java Flyway results for the external CLI parity check.
 */
@Testcontainers
class MigrationHistoryExportIntegrationTest {
    private static final String DATABASE = "migration_cli_test";

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17"))
                    .withDatabaseName(DATABASE)
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void exportJavaSchemaAndHistory() throws Exception {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations(MigrationSql.location())
                .load()
                .migrate();

        Path target = Path.of("target");
        Files.createDirectories(target);
        try (Statement statement = POSTGRES.createConnection("").createStatement();
                ResultSet result = statement.executeQuery(historyQuery());
                var writer = Files.newBufferedWriter(target.resolve("migration-java-history.tsv"))) {
            while (result.next()) {
                writer.write(
                        result.getString("version") + "\t"
                                + result.getString("description") + "\t"
                                + result.getString("type") + "\t"
                                + result.getString("script") + "\t"
                                + result.getString("checksum") + "\t"
                                + result.getString("success") + "\n");
            }
        }

        var dump = POSTGRES.execInContainer(
                "pg_dump",
                "-U",
                POSTGRES.getUsername(),
                "-d",
                DATABASE,
                "--schema-only",
                "--no-owner",
                "--no-privileges");
        assertThat(dump.getExitCode()).isZero();
        Files.writeString(target.resolve("migration-java-schema.sql"), dump.getStdout());

        long migrationCount;
        try (var paths = Files.list(MigrationSql.path())) {
            migrationCount = paths.filter(path -> path.getFileName().toString().matches("V.*__.*\\.sql")).count();
        }
        assertThat(Files.readAllLines(target.resolve("migration-java-history.tsv"))).hasSize((int) migrationCount);
    }

    static String historyQuery() {
        return "SELECT COALESCE(version, '<null>') AS version, description, type, script, "
                + "COALESCE(checksum::text, '<null>') AS checksum, success::text AS success "
                + "FROM flyway_schema_history WHERE type = 'SQL' ORDER BY installed_rank";
    }
}
