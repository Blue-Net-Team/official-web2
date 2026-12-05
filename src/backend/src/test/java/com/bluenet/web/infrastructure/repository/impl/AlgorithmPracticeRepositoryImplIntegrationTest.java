package com.bluenet.web.infrastructure.repository.impl;

import com.bluenet.web.DBIntegrationTest;
import com.bluenet.web.domain.model.entity.AlgorithmJudgeJob;
import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.enumerate.AlgorithmJudgeScene;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.vo.practice.AlgorithmPracticeProblemEntry;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeQueryRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeSubmissionRepository;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlgorithmPracticeRepositoryImplIntegrationTest extends DBIntegrationTest {
    @Autowired
    private AlgorithmPracticeSubmissionRepository submissionRepository;
    @Autowired
    private AlgorithmPracticeQueryRepository queryRepository;
    @Autowired
    private AlgorithmProblemRepository problemRepository;
    @Autowired
    private AlgorithmJudgeJobRepository jobRepository;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void shouldPersistAttemptsAndAggregateVisibleProgressInOnePageQuery() {
        AlgorithmProblem ready = saveProblem("Practice A+B", AlgorithmProblemScope.BANK, "READY");
        AlgorithmProblem draft = saveProblem("Practice Draft", AlgorithmProblemScope.BANK, "DRAFT");
        saveProblem("Practice Private", AlgorithmProblemScope.PRIVATE, "READY");
        saveLimit(ready, "python");
        saveLimit(ready, "cpp");

        saveSubmission(7L, ready, JudgeCaseStatus.WA, "2026-01-01T10:00:00", "wa-1");
        saveSubmission(7L, ready, JudgeCaseStatus.AC, "2026-01-02T10:00:00", "ac");
        saveSubmission(7L, ready, JudgeCaseStatus.WA, "2026-01-03T10:00:00", "wa-latest");
        saveSubmission(8L, ready, JudgeCaseStatus.AC, "2026-01-04T10:00:00", "other-user");

        var page = queryRepository.findVisibleProblems(7L, "Practice", null, PageRequest.of(0, 1));

        assertThat(page.getTotalElements()).isEqualTo(1);
        AlgorithmPracticeProblemEntry entry = page.getContent().getFirst();
        assertThat(entry.id()).isEqualTo(ready.getId());
        assertThat(entry.languages()).containsExactly("cpp", "python");
        assertThat(entry.progress()).isEqualTo(PracticeProgressStatus.ACCEPTED);
        assertThat(entry.firstAcceptedAt()).isEqualTo(LocalDateTime.parse("2026-01-02T10:00:00"));
        assertThat(entry.latestResultCode()).isEqualTo(JudgeCaseStatus.WA);
        assertThat(
                queryRepository.findVisibleProblems(
                        7L,
                        null,
                        ProgrammingLanguage.CPP,
                        PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(
                queryRepository.findVisibleProblems(
                        7L,
                        null,
                        ProgrammingLanguage.JAVA,
                        PageRequest.of(0, 10)).getTotalElements()).isZero();
        assertThat(
                queryRepository.findVisibleProblems(
                        9L,
                        null,
                        null,
                        PageRequest.of(0, 10)).getContent().getFirst().progress())
                                .isEqualTo(PracticeProgressStatus.NOT_SUBMITTED);
        assertThat(draft.getId()).isNotNull();
    }

    @Test
    void shouldQueryHistoryLatestLanguageAndDeletePracticeJobsWithoutTouchingOtherProblems() {
        AlgorithmProblem problem = saveProblem("Delete Practice", AlgorithmProblemScope.BANK, "READY");
        AlgorithmProblem other = saveProblem("Other Practice", AlgorithmProblemScope.BANK, "READY");
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                7L,
                problem.getId(),
                ProgrammingLanguage.PYTHON,
                "snapshot");
        submissionRepository.save(submission);
        AlgorithmJudgeJob job = AlgorithmJudgeJob.createPractice(
                problem.getId(),
                submission.getId(),
                7L,
                ProgrammingLanguage.PYTHON,
                "snapshot",
                AlgorithmTestcaseType.FORMAL,
                null);
        jobRepository.save(job);
        AlgorithmJudgeJob run = AlgorithmJudgeJob.createPractice(
                problem.getId(),
                null,
                7L,
                ProgrammingLanguage.PYTHON,
                "run",
                AlgorithmTestcaseType.DEFAULT_RUN,
                null);
        jobRepository.save(run);
        AlgorithmJudgeJob otherJob = AlgorithmJudgeJob.createPractice(
                other.getId(),
                null,
                7L,
                ProgrammingLanguage.PYTHON,
                "other",
                AlgorithmTestcaseType.CUSTOM_RUN,
                "1");
        jobRepository.save(otherJob);

        assertThat(jobRepository.findById(job.getId())).get()
                .extracting(AlgorithmJudgeJob::getScene, AlgorithmJudgeJob::getProblemId)
                .containsExactly(AlgorithmJudgeScene.PRACTICE, problem.getId());
        assertThat(jobRepository.existsActivePracticeByProblemId(problem.getId())).isTrue();
        assertThat(
                submissionRepository.findByUserIdAndProblemId(
                        7L,
                        problem.getId(),
                        PageRequest.of(0, 10)).getContent()).hasSize(1);
        assertThat(
                submissionRepository.findLatestByUserIdAndProblemIdAndLanguage(
                        7L,
                        problem.getId(),
                        "python")).get()
                                .extracting(AlgorithmPracticeSubmission::getSourceCode)
                                .isEqualTo("snapshot");
        assertThat(jobRepository.countActiveByUserIdAndScene(7L, AlgorithmJudgeScene.PRACTICE)).isEqualTo(3);

        List<Long> jobIds = jobRepository.findPracticeIdsByProblemId(problem.getId());
        jobRepository.deletePracticeByProblemId(problem.getId());
        submissionRepository.deleteByProblemId(problem.getId());

        assertThat(jobIds).containsExactlyInAnyOrder(job.getId(), run.getId());
        assertThat(jobRepository.findById(otherJob.getId())).isPresent();
        assertThat(submissionRepository.findById(submission.getId())).isEmpty();
        assertThat(jobRepository.existsActivePracticeByProblemId(problem.getId())).isFalse();
    }

    private AlgorithmProblem saveProblem(String title, AlgorithmProblemScope scope, String status) {
        AlgorithmProblem problem = AlgorithmProblem.create(
                title,
                AlgorithmProblemTest.validContent(),
                scope,
                null,
                1L);
        problemRepository.save(problem);
        jdbc.update(
                "INSERT INTO tb_judge_problem_config "
                        + "(problem_id, generator_language, generator_object_key, generator_object_hash, status) "
                        + "VALUES (?, 'python', ?, 'hash', ?)",
                problem.getId(),
                "problems/" + problem.getId() + "/current/generator.py",
                status);
        return problem;
    }

    private void saveLimit(AlgorithmProblem problem, String language) {
        Long configId = jdbc.queryForObject(
                "SELECT id FROM tb_judge_problem_config WHERE problem_id = ?",
                Long.class,
                problem.getId());
        jdbc.update(
                "INSERT INTO tb_judge_language_limit "
                        + "(problem_id, language, time_limit_ms, memory_limit_kb, confirmed, confirmed_at, source_config_id) "
                        + "VALUES (?, ?, 1000, 262144, TRUE, CURRENT_TIMESTAMP, ?)",
                problem.getId(),
                language,
                configId);
    }

    private void saveSubmission(
            Long userId, AlgorithmProblem problem, JudgeCaseStatus result, String judgedAt, String code) {
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                userId,
                problem.getId(),
                ProgrammingLanguage.PYTHON,
                code);
        submission.markSucceeded(result, result == JudgeCaseStatus.AC ? 1 : 0, 1, 10, 100);
        submission.setJudgedAt(LocalDateTime.parse(judgedAt));
        submission.setCreatedAt(LocalDateTime.parse(judgedAt));
        submissionRepository.save(submission);
    }
}
