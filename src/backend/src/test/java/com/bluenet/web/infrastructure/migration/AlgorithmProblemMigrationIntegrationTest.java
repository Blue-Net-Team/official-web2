package com.bluenet.web.infrastructure.migration;

import com.bluenet.web.testsupport.MigrationSql;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@DisplayName("AlgorithmProblem 数据迁移集成测试")
class AlgorithmProblemMigrationIntegrationTest {
    private static final String MIGRATIONS = MigrationSql.location();

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17"))
                    .withDatabaseName("migration_test")
                    .withUsername("test")
                    .withPassword("test");

    @Test
    void migrate_shouldConvertAlgorithmQuestionsWithoutChangingRuntimeDataOrObjectKeys() {
        DataSource dataSource = dataSource();
        flyway(dataSource, "30").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        insertLegacyData(jdbc);

        flyway(dataSource, null).migrate();

        Map<String, Object> problem = jdbc.queryForMap(
                "SELECT p.*, q.algorithm_problem_id FROM tb_algorithm_problem p "
                        + "JOIN tb_assessment_question q ON q.algorithm_problem_id = p.id WHERE q.id = 101");
        assertThat(problem.get("title")).isEqualTo("Legacy A+B");
        assertThat(problem.get("scope")).isEqualTo("PRIVATE");
        assertThat(problem.get("algorithm_problem_id")).isEqualTo(problem.get("id"));
        assertThat(
                jdbc.queryForObject(
                        "SELECT algorithm_problem_id FROM tb_assessment_question WHERE id = 102",
                        Long.class)).isNull();

        Long problemId = ((Number) problem.get("id")).longValue();
        assertThat(jdbc.queryForObject("SELECT problem_id FROM tb_judge_problem_config WHERE id = 201", Long.class))
                .isEqualTo(problemId);
        assertThat(jdbc.queryForObject("SELECT problem_id FROM tb_judge_standard_solution WHERE id = 301", Long.class))
                .isEqualTo(problemId);
        assertThat(jdbc.queryForObject("SELECT problem_id FROM tb_judge_test_case WHERE id = 401", Long.class))
                .isEqualTo(problemId);
        assertThat(jdbc.queryForObject("SELECT problem_id FROM tb_judge_language_limit WHERE id = 501", Long.class))
                .isEqualTo(problemId);
        assertThat(jdbc.queryForObject("SELECT status FROM tb_judge_problem_config WHERE id = 201", String.class))
                .isEqualTo("READY");
        assertThat(jdbc.queryForObject("SELECT input_object_key FROM tb_judge_test_case WHERE id = 401", String.class))
                .isEqualTo("questions/101/current/testcases/1-hash.in");

        assertThat(jdbc.queryForObject("SELECT content FROM tb_assessment_answer WHERE id = 601", String.class))
                .isEqualTo("print(3)");
        assertThat(jdbc.queryForObject("SELECT question_id FROM tb_algorithm_judge_job WHERE id = 701", Long.class))
                .isEqualTo(101L);
        assertThat(jdbc.queryForObject("SELECT answer_id FROM tb_assessment_judgement WHERE id = 801", Long.class))
                .isEqualTo(601L);
        assertThat(
                jdbc.queryForObject(
                        "SELECT score FROM tb_assessment_judgement WHERE id = 801",
                        java.math.BigDecimal.class))
                                .isEqualByComparingTo("100.00");
    }

    private void insertLegacyData(JdbcTemplate jdbc) {
        jdbc.update(
                "INSERT INTO tb_assessment_question "
                        + "(id, assessment_time_id, question_no, question_type, title, content, score) VALUES "
                        + "(101, 1, 1, 'algorithm', 'Legacy A+B', "
                        + "'{\"type\":\"algorithm\",\"content\":\"sum\",\"starterCode\":{\"python\":\"print(3)\"}}'::jsonb, 100),"
                        // Insert higher legacy ID first: remapping its config to problem_id=2
                        // collides with question_id=2 unless the legacy unique constraint is dropped.
                        + "(2, 1, 2, 'algorithm', 'Second Legacy', "
                        + "'{\"type\":\"algorithm\",\"content\":\"subtract\"}'::jsonb, 50),"
                        + "(102, 1, 3, 'FILE_UPLOAD', 'Upload', '{\"type\":\"file_upload\",\"content\":\"upload\"}'::jsonb, 50)");
        jdbc.update(
                "INSERT INTO tb_judge_problem_config "
                        + "(id, question_id, generator_language, generator_object_key, generator_object_hash, status) "
                        + "VALUES (201, 101, 'python', 'questions/101/current/generator/gen.py', 'gen-hash', 'READY')");
        jdbc.update(
                "INSERT INTO tb_judge_problem_config "
                        + "(id, question_id, generator_language, generator_object_key, generator_object_hash, status) "
                        + "VALUES (202, 2, 'python', 'questions/2/current/generator/gen.py', 'gen-hash-2', 'DRAFT')");
        jdbc.update(
                "INSERT INTO tb_judge_standard_solution "
                        + "(id, config_id, question_id, language, object_key, object_hash, primary_solution, benchmark_status) "
                        + "VALUES (301, 201, 101, 'python', 'questions/101/current/standard/main.py', 'std-hash', true, 'SUCCESS')");
        jdbc.update(
                "INSERT INTO tb_judge_test_case "
                        + "(id, config_id, question_id, case_no, category, input_object_key, input_object_hash, "
                        + "output_object_key, output_object_hash) VALUES "
                        + "(401, 201, 101, 1, 'NORMAL', 'questions/101/current/testcases/1-hash.in', 'in-hash', "
                        + "'questions/101/current/testcases/1-hash.out', 'out-hash')");
        jdbc.update(
                "INSERT INTO tb_judge_language_limit "
                        + "(id, question_id, language, time_limit_ms, memory_limit_kb, confirmed, source_config_id) "
                        + "VALUES (501, 101, 'python', 1000, 262144, true, 201)");
        jdbc.update(
                "INSERT INTO tb_assessment_answer (id, user_id, question_id, content, language) "
                        + "VALUES (601, 9, 101, 'print(3)', 'python')");
        jdbc.update(
                "INSERT INTO tb_algorithm_judge_job "
                        + "(id, answer_id, question_id, assessment_time_id, user_id, language, source_code, testcase_type, status) "
                        + "VALUES (701, 601, 101, 1, 9, 'python', 'print(3)', 'FORMAL', 'SUCCEEDED')");
        jdbc.update(
                "INSERT INTO tb_assessment_judgement "
                        + "(id, answer_id, question_id, assessment_time_id, user_id, score, max_score, status, source) "
                        + "VALUES (801, 601, 101, 1, 9, 100, 100, 'COMPLETED', 'AUTO')");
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
        if (target != null) {
            configuration.target(target);
        }
        return configuration.load();
    }
}
