package com.bluenet.web.infrastructure.migration;

import com.bluenet.web.testsupport.MigrationSql;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class AlgorithmProblemLegacyConstraintMigrationIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17"))
                    .withDatabaseName("legacy_constraint_test")
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void migrateShouldAcceptLegacySchemaWithoutExpectedUniqueConstraints() throws Exception {
        DataSource dataSource = dataSource();
        flyway(dataSource, "30").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("ALTER TABLE tb_judge_problem_config DROP CONSTRAINT uk_judge_problem_config_question");
        jdbc.execute("ALTER TABLE tb_judge_language_limit DROP CONSTRAINT uk_judge_language_limit_question_language");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> migrations = List.of(
                    executor.submit(() -> flyway(dataSource(), null).migrate()),
                    executor.submit(() -> flyway(dataSource(), null).migrate()));
            for (Future<?> migration : migrations) {
                migration.get(60, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM pg_constraint WHERE conname = 'uk_judge_problem_config_problem'",
                        Long.class)).isEqualTo(1);
        assertThat(
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM pg_constraint WHERE conname = 'uk_judge_language_limit_problem_language'",
                        Long.class)).isEqualTo(1);
        assertThat(
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '32' AND success = TRUE",
                        Long.class)).isEqualTo(1);
        jdbc.execute("CREATE TABLE duplicate_constraint_test (id INTEGER)");
        flyway(dataSource, null).migrate();
        jdbc.execute("ALTER TABLE duplicate_constraint_test ADD CONSTRAINT duplicate_constraint UNIQUE (id)");
        jdbc.execute(
                "DO $$ BEGIN ALTER TABLE duplicate_constraint_test "
                        + "ADD CONSTRAINT duplicate_constraint UNIQUE (id); "
                        + "EXCEPTION WHEN duplicate_table THEN NULL; END $$");
    }

    private DataSource dataSource() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUsername(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        return dataSource;
    }

    private Flyway flyway(DataSource dataSource, String target) {
        var configuration = Flyway.configure()
                .dataSource(dataSource)
                .outOfOrder(true)
                .locations(MigrationSql.location());
        if (target != null)
            configuration.target(target);
        return configuration.load();
    }
}
