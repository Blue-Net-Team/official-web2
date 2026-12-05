package com.bluenet.web.application.service.impl;

import com.bluenet.web.DBIntegrationTest;
import com.bluenet.web.application.command.algorithm_practice.AlgorithmPracticeCommands;
import com.bluenet.web.application.result.algorithm_practice.AlgorithmPracticeResult;
import com.bluenet.web.application.service.AlgorithmPracticeAppService;
import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.exception.Forbidden;
import com.bluenet.web.domain.model.entity.AlgorithmJudgeJob;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.entity.User;
import com.bluenet.web.domain.model.enumerate.AlgorithmJudgeScene;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeSubmissionRepository;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.infrastructure.adapter.LoginContext;
import com.bluenet.web.infrastructure.judge.AlgorithmJudgeJobPublisher;
import com.bluenet.web.infrastructure.judge.AlgorithmPracticeAbuseGuard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlgorithmPracticeAppServiceImplIntegrationTest extends DBIntegrationTest {
    @Autowired
    private AlgorithmPracticeAppService service;
    @Autowired
    private AlgorithmProblemRepository problemRepository;
    @Autowired
    private AlgorithmPracticeSubmissionRepository submissionRepository;
    @Autowired
    private AlgorithmJudgeJobRepository jobRepository;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private AlgorithmJudgeJobPublisher publisher;
    @MockitoBean
    private AlgorithmPracticeAbuseGuard abuseGuard;

    @AfterEach
    void clearLogin() {
        LoginContext.clear();
    }

    @Test
    void listAndDetailShouldBeReadyOnlyAndSanitizeFormalData() {
        AlgorithmProblem ready = readyProblem("Safe Practice");
        AlgorithmProblem draft = problem("Draft Practice", AlgorithmProblemScope.BANK, "DRAFT");
        problem("Private Practice", AlgorithmProblemScope.PRIVATE, "READY");
        login(7L);

        var page = service.listProblems("Practice", null, PageRequest.of(0, 10));
        AlgorithmPracticeResult.ProblemDetail detail = service.getProblem(ready.getId());

        assertThat(page.getContent()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(ready.getId());
            assertThat(item.progress()).isEqualTo(PracticeProgressStatus.NOT_SUBMITTED);
            assertThat(item.languages()).containsExactly("python");
        });
        assertThat(detail.content().getTestCases()).isNull();
        assertThat(detail.content().getStarterCode()).containsKey("python");
        assertThat(detail.languageLimits()).singleElement()
                .satisfies(limit -> assertThat(limit.timeLimitMs()).isEqualTo(1000));
        assertThat(detail).hasNoNullFieldsOrPropertiesExcept("content");
        assertThat(draft.getId()).isNotNull();
        assertThat(ready.getContent().getTestCases()).isNotNull();
    }

    @Test
    void debugRunsShouldNotCreateSubmissionHistory() {
        AlgorithmProblem problem = readyProblem("Run Practice");
        login(7L);

        AlgorithmPracticeResult.SubmitResult defaultRun = service.run(
                new AlgorithmPracticeCommands.RunCommand(
                        problem.getId(), ProgrammingLanguage.PYTHON, "print(1)", null, null));
        AlgorithmPracticeResult.SubmitResult customRun = service.run(
                new AlgorithmPracticeCommands.RunCommand(
                        problem.getId(), ProgrammingLanguage.PYTHON, "print(input())",
                        AlgorithmTestcaseType.CUSTOM_RUN, "8"));

        assertThat(jobRepository.findById(defaultRun.judgeJobId())).get().satisfies(job -> {
            assertThat(job.getScene()).isEqualTo(AlgorithmJudgeScene.PRACTICE);
            assertThat(job.getPracticeSubmissionId()).isNull();
            assertThat(job.getQuestionId()).isNull();
        });
        assertThat(jobRepository.findById(customRun.judgeJobId())).get()
                .extracting(AlgorithmJudgeJob::getCustomInput)
                .isEqualTo("8");
        assertThat(service.listSubmissions(problem.getId(), PageRequest.of(0, 10)).getTotalElements()).isZero();
        verify(publisher).publishPractice(defaultRun.judgeJobId(), AlgorithmTestcaseType.DEFAULT_RUN);
        verify(publisher).publishPractice(customRun.judgeJobId(), AlgorithmTestcaseType.CUSTOM_RUN);
        assertThatThrownBy(
                () -> service.run(
                        new AlgorithmPracticeCommands.RunCommand(
                                problem.getId(), ProgrammingLanguage.PYTHON, "code", AlgorithmTestcaseType.FORMAL,
                                null)))
                                        .isInstanceOf(BadRequest.class);
    }

    @Test
    void submitShouldKeepIndependentAttemptsAndEnforceOwnershipAndCurrentVisibility() {
        AlgorithmProblem problem = readyProblem("Submit Practice");
        login(7L);

        AlgorithmPracticeResult.SubmitResult first = service.submit(
                new AlgorithmPracticeCommands.SubmitCommand(problem.getId(), ProgrammingLanguage.PYTHON, "v1"));
        AlgorithmPracticeResult.SubmitResult second = service.submit(
                new AlgorithmPracticeCommands.SubmitCommand(problem.getId(), ProgrammingLanguage.PYTHON, "v2"));

        assertThat(first.submissionId()).isNotEqualTo(second.submissionId());
        assertThat(service.listSubmissions(problem.getId(), PageRequest.of(0, 10)).getContent())
                .extracting(AlgorithmPracticeResult.SubmissionSummary::id)
                .containsExactly(second.submissionId(), first.submissionId());
        assertThat(service.getSubmission(first.submissionId()).sourceCode()).isEqualTo("v1");
        assertThat(jobRepository.findById(first.judgeJobId())).get().satisfies(job -> {
            assertThat(job.getProblemId()).isEqualTo(problem.getId());
            assertThat(job.getPracticeSubmissionId()).isEqualTo(first.submissionId());
            assertThat(job.getAnswerId()).isNull();
        });
        verify(publisher).publishPractice(first.judgeJobId(), AlgorithmTestcaseType.FORMAL);

        login(8L);
        assertThatThrownBy(() -> service.getSubmission(first.submissionId())).isInstanceOf(Forbidden.class);
        assertThatThrownBy(() -> service.getJob(first.judgeJobId())).isInstanceOf(Forbidden.class);

        login(7L);
        problem.changeScope(AlgorithmProblemScope.PRIVATE);
        problemRepository.save(problem);
        assertThatThrownBy(() -> service.listSubmissions(problem.getId(), PageRequest.of(0, 10)))
                .isInstanceOf(Forbidden.class);
        assertThatThrownBy(() -> service.getSubmission(first.submissionId())).isInstanceOf(Forbidden.class);
        assertThatThrownBy(() -> service.getJob(first.judgeJobId())).isInstanceOf(Forbidden.class);
        assertThat(submissionRepository.findById(first.submissionId())).isPresent();
    }

    private void login(Long id) {
        LoginContext.clear();
        User user = mock(User.class);
        when(user.getId()).thenReturn(id);
        LoginContext.set(user, null);
    }

    private AlgorithmProblem readyProblem(String title) {
        return problem(title, AlgorithmProblemScope.BANK, "READY");
    }

    private AlgorithmProblem problem(String title, AlgorithmProblemScope scope, String status) {
        AlgorithmContent content = AlgorithmProblemTest.validContent().deepCopy();
        AlgorithmContent.TestCase secret = new AlgorithmContent.TestCase();
        secret.setInput("secret input");
        secret.setExpectedOutput("secret output");
        content.setTestCases(List.of(secret));
        AlgorithmContent.TestCase runCase = new AlgorithmContent.TestCase();
        runCase.setInput("1 2");
        runCase.setExpectedOutput("3");
        content.setRunTestCases(List.of(runCase));
        AlgorithmProblem problem = AlgorithmProblem.create(title, content, scope, null, 1L);
        problemRepository.save(problem);
        jdbc.update(
                "INSERT INTO tb_judge_problem_config "
                        + "(problem_id, generator_language, generator_object_key, generator_object_hash, status) "
                        + "VALUES (?, 'python', 'generator.py', 'hash', ?)",
                problem.getId(),
                status);
        Long configId = jdbc.queryForObject(
                "SELECT id FROM tb_judge_problem_config WHERE problem_id = ?",
                Long.class,
                problem.getId());
        jdbc.update(
                "INSERT INTO tb_judge_language_limit "
                        + "(problem_id, language, time_limit_ms, memory_limit_kb, confirmed, source_config_id) "
                        + "VALUES (?, 'python', 1000, 262144, TRUE, ?)",
                problem.getId(),
                configId);
        return problem;
    }
}
