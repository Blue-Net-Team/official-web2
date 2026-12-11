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

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class AlgorithmProblemPartialMigrationIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17"))
                    .withDatabaseName("partial_migration_test")
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void retryShouldRecreateConstraintsDroppedByPartialV31() {
        DataSource dataSource = dataSource();
        flyway(dataSource, "30.1").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        // 模拟 V31 已重命名旧列、删除旧约束，但在后续语句失败的现场。
        jdbc.execute("ALTER TABLE tb_judge_problem_config RENAME COLUMN question_id TO problem_id");
        jdbc.execute("ALTER TABLE tb_judge_standard_solution RENAME COLUMN question_id TO problem_id");
        jdbc.execute("ALTER TABLE tb_judge_test_case RENAME COLUMN question_id TO problem_id");
        jdbc.execute("ALTER TABLE tb_judge_language_limit RENAME COLUMN question_id TO problem_id");
        jdbc.execute("ALTER TABLE tb_judge_problem_config DROP CONSTRAINT uk_judge_problem_config_question");
        jdbc.execute("ALTER TABLE tb_judge_language_limit DROP CONSTRAINT uk_judge_language_limit_question_language");

        flyway(dataSource, null).migrate();

        assertThat(
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM pg_constraint WHERE conname = 'uk_judge_problem_config_problem'",
                        Long.class)).isEqualTo(1);
        assertThat(
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '32' AND success = TRUE",
                        Long.class)).isEqualTo(1);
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
