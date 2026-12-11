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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class AlgorithmPracticeMigrationIntegrationTest {
    private static final String MIGRATIONS = MigrationSql.location();

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17"))
                    .withDatabaseName("practice_migration_test")
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void migrateShouldBackfillAssessmentAndEnforcePracticeScenes() {
        DataSource dataSource = dataSource();
        flyway(dataSource, "31").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update(
                "INSERT INTO tb_algorithm_problem (id, title, content, scope) VALUES "
                        + "(10, 'A+B', '{\"type\":\"algorithm\",\"starterCode\":{\"python\":\"\"}}'::jsonb, 'BANK')");
        jdbc.update(
                "INSERT INTO tb_assessment_question "
                        + "(id, assessment_time_id, question_no, question_type, title, algorithm_problem_id) "
                        + "VALUES (20, 30, 1, 'ALGORITHM', 'A+B', 10)");
        jdbc.update(
                "INSERT INTO tb_algorithm_judge_job "
                        + "(id, answer_id, question_id, assessment_time_id, user_id, language, source_code, testcase_type, status) "
                        + "VALUES (40, 50, 20, 30, 60, 'python', 'print(1)', 'FORMAL', 'SUCCEEDED')");

        flyway(dataSource, null).migrate();
        flyway(dataSource, null).migrate();

        assertThat(jdbc.queryForMap("SELECT scene, problem_id FROM tb_algorithm_judge_job WHERE id = 40"))
                .containsEntry("scene", "ASSESSMENT")
                .containsEntry("problem_id", 10L);
        jdbc.update(
                "INSERT INTO tb_algorithm_practice_submission "
                        + "(id, user_id, problem_id, language, source_code, status) "
                        + "VALUES (70, 60, 10, 'python', 'print(1)', 'PENDING')");
        jdbc.update(
                "INSERT INTO tb_algorithm_judge_job "
                        + "(id, scene, problem_id, practice_submission_id, user_id, language, source_code, testcase_type, status) "
                        + "VALUES (80, 'PRACTICE', 10, 70, 60, 'python', 'print(1)', 'FORMAL', 'PENDING')");

        assertThatThrownBy(
                () -> jdbc.update(
                        "INSERT INTO tb_algorithm_judge_job "
                                + "(id, scene, problem_id, user_id, language, source_code, testcase_type, status) "
                                + "VALUES (81, 'PRACTICE', 10, 60, 'python', 'code', 'FORMAL', 'PENDING')"))
                                        .hasMessageContaining("ck_algorithm_judge_job_practice_submission");
        assertThatThrownBy(
                () -> jdbc.update(
                        "INSERT INTO tb_algorithm_judge_job "
                                + "(id, scene, problem_id, question_id, assessment_time_id, user_id, language, source_code, testcase_type, status) "
                                + "VALUES (82, 'PRACTICE', 10, 20, 30, 60, 'python', 'code', 'DEFAULT_RUN', 'PENDING')"))
                                        .hasMessageContaining("ck_algorithm_judge_job_practice_fields");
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
        var configuration = Flyway.configure().dataSource(dataSource).locations(MIGRATIONS);
        if (target != null)
            configuration.target(target);
        return configuration.load();
    }
}
