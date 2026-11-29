package com.bluenet.web.application.service.impl;

import com.bluenet.web.DBIntegrationTest;
import com.bluenet.web.application.command.assessment_question.AssessmentQuestionCommands;
import com.bluenet.web.application.command.judge.JudgeProblemConfigCommands;
import com.bluenet.web.application.result.assessment.AssessmentQuestionResult;
import com.bluenet.web.application.service.AlgorithmProblemAppService;
import com.bluenet.web.application.service.AssessmentQuestionAppService;
import com.bluenet.web.application.service.JudgeProblemConfigAdminService;
import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.entity.AssessmentTime;
import com.bluenet.web.domain.model.entity.JudgeProblemConfig;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.enumerate.Direction;
import com.bluenet.web.domain.model.enumerate.QuestionType;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.domain.repository.AssessmentTimeRepository;
import com.bluenet.web.domain.repository.JudgeProblemConfigRepository;
import com.bluenet.web.infrastructure.judge.JudgeTestDataGenerationPublisher;
import com.bluenet.web.testsupport.fixture.AssessmentFixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

class AssessmentAlgorithmQuestionAppServiceIntegrationTest extends DBIntegrationTest {
    @Autowired
    private AssessmentQuestionAppService questionAppService;
    @Autowired
    private AlgorithmProblemRepository problemRepository;
    @Autowired
    private AssessmentTimeRepository timeRepository;
    @Autowired
    private JudgeProblemConfigRepository configRepository;
    @Autowired
    private JudgeProblemConfigAdminService configAdminService;
    @MockitoBean
    private JudgeTestDataGenerationPublisher generationPublisher;
    @Autowired
    private AlgorithmProblemAppService problemAppService;
    @Autowired
    private AlgorithmProblemRepository algorithmProblemRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    private int epochSequence;

    @Test
    void reference_shouldReuseReadyBankProblemWithoutGeneration() {
        AssessmentTime time = time();
        AlgorithmProblem problem = readyProblem(AlgorithmProblemScope.BANK);
        Long configId = configRepository.findIdByProblemId(problem.getId()).orElseThrow();

        AssessmentQuestionResult result = questionAppService.createAlgorithmQuestion(
                7L,
                command(time, AssessmentQuestionCommands.AlgorithmSourceMode.REFERENCE, problem.getId(), null));

        assertThat(result.algorithmProblemId()).isEqualTo(problem.getId());
        assertThat(result.title()).isEqualTo(problem.getTitle());
        assertThat(result.content()).isEqualTo(problem.getContent());
        assertThat(configRepository.findIdByProblemId(problem.getId())).contains(configId);
        verifyNoInteractions(generationPublisher);
    }

    @Test
    void reference_shouldRejectNonReadyProblem() {
        AssessmentTime time = time();
        AlgorithmProblem problem = AlgorithmProblem.create(
                "Draft",
                AlgorithmProblemTest.validContent(),
                AlgorithmProblemScope.BANK,
                null,
                7L);
        problemRepository.save(problem);

        assertThatThrownBy(
                () -> questionAppService.createAlgorithmQuestion(
                        7L,
                        command(time, AssessmentQuestionCommands.AlgorithmSourceMode.REFERENCE, problem.getId(), null)))
                                .isInstanceOf(DataConflict.class);
    }

    @Test
    void newMode_shouldCreatePrivateProblemByDefault() {
        AssessmentTime time = time();

        AssessmentQuestionResult result = questionAppService.createAlgorithmQuestion(
                7L,
                command(time, AssessmentQuestionCommands.AlgorithmSourceMode.NEW, null, null));

        AlgorithmProblem problem = problemRepository.findById(result.algorithmProblemId()).orElseThrow();
        assertThat(problem.getScope()).isEqualTo(AlgorithmProblemScope.PRIVATE);
        assertThat(problem.getCreatedBy()).isEqualTo(7L);
        assertThat(problem.getContent().getStarterCode()).containsKey("python");
    }

    @Test
    void fork_shouldCopyJudgeSourceAsIndependentDraft() {
        AssessmentTime time = time();
        AlgorithmProblem source = readyProblem(AlgorithmProblemScope.BANK);

        AssessmentQuestionResult result = questionAppService.createAlgorithmQuestion(
                8L,
                command(time, AssessmentQuestionCommands.AlgorithmSourceMode.FORK, null, source.getId()));

        AlgorithmProblem fork = problemRepository.findById(result.algorithmProblemId()).orElseThrow();
        assertThat(fork.getId()).isNotEqualTo(source.getId());
        assertThat(fork.getSourceProblemId()).isEqualTo(source.getId());
        assertThat(fork.getScope()).isEqualTo(AlgorithmProblemScope.PRIVATE);
        assertThat(fork.getContent()).isNotSameAs(source.getContent());
        JudgeProblemConfig forkConfig = configRepository.findByProblemId(fork.getId()).orElseThrow();
        assertThat(forkConfig.getStatus()).isEqualTo("DRAFT");
        assertThat(forkConfig.getGeneratorObjectKey()).contains("problems/" + fork.getId() + "/current/");
        verifyNoInteractions(generationPublisher);
    }

    @Test
    void deleteReference_shouldKeepSharedProblemAndConfiguration() {
        AlgorithmProblem problem = readyProblem(AlgorithmProblemScope.BANK);
        AssessmentQuestionResult first = questionAppService.createAlgorithmQuestion(
                7L,
                command(time(), AssessmentQuestionCommands.AlgorithmSourceMode.REFERENCE, problem.getId(), null));
        questionAppService.createAlgorithmQuestion(
                7L,
                command(time(), AssessmentQuestionCommands.AlgorithmSourceMode.REFERENCE, problem.getId(), null));

        questionAppService.deleteQuestion(first.id());

        assertThat(problemRepository.findById(problem.getId())).isPresent();
        assertThat(configRepository.findByProblemId(problem.getId())).isPresent();
        assertThat(problemRepository.countReferences(problem.getId())).isEqualTo(1);
    }

    @Test
    void referenceAndUpdate_shouldSerializeOnProblemRowLock() throws Exception {
        AlgorithmProblem problem = readyProblem(AlgorithmProblemScope.BANK);
        AssessmentTime time = time();
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> updater = executor.submit(() -> transactionTemplate.executeWithoutResult(transaction -> {
                AlgorithmProblem lockedProblem = algorithmProblemRepository.findByIdForUpdate(problem.getId())
                        .orElseThrow();
                locked.countDown();
                try {
                    assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(ex);
                }
                lockedProblem.updateContent("Updated while locked", lockedProblem.getContent());
                algorithmProblemRepository.save(lockedProblem);
            }));
            assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
            Future<AssessmentQuestionResult> reference = executor.submit(
                    () -> questionAppService.createAlgorithmQuestion(
                            7L,
                            command(
                                    time,
                                    AssessmentQuestionCommands.AlgorithmSourceMode.REFERENCE,
                                    problem.getId(),
                                    null)));

            Thread.sleep(200);
            assertThat(reference.isDone()).isFalse();
            release.countDown();
            updater.get(10, TimeUnit.SECONDS);
            assertThat(reference.get(10, TimeUnit.SECONDS).title()).isEqualTo("Updated while locked");
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    private AssessmentQuestionCommands.CreateAssessmentQuestionCommand command(
            AssessmentTime time,
            AssessmentQuestionCommands.AlgorithmSourceMode mode,
            Long problemId,
            Long sourceProblemId) {
        return new AssessmentQuestionCommands.CreateAssessmentQuestionCommand(
                time.getId(), 1, QuestionType.ALGORITHM, "Ignored when referencing",
                AlgorithmProblemTest.validContent(), null, new BigDecimal("10"),
                mode, problemId, sourceProblemId, null);
    }

    private AssessmentTime time() {
        return AssessmentFixture.timeBuilder()
                .direction(Direction.COMPUTER_VISION)
                .grade(2024)
                .epoch(++epochSequence)
                .withinNow()
                .save(timeRepository);
    }

    private AlgorithmProblem readyProblem(AlgorithmProblemScope scope) {
        AlgorithmProblem problem = AlgorithmProblem.create(
                "Ready A+B",
                AlgorithmProblemTest.validContent(),
                scope,
                null,
                7L);
        problemRepository.save(problem);
        configAdminService.upsert(
                problem.getId(),
                new JudgeProblemConfigCommands.UpsertCommand(
                        "python", "print(3)", "python", 5, new BigDecimal("1.5"), 50, 50,
                        List.of(new JudgeProblemConfigCommands.StandardSolutionCommand("python", "print(3)", true)),
                        List.of(
                                new JudgeProblemConfigCommands.TestcaseConfigCommand(
                                        1, "NORMAL", new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(
                                                Map.of("value", 3)),
                                        new BigDecimal("1"), true, false, "basic"))));
        JudgeProblemConfig current = configRepository.findByProblemId(problem.getId()).orElseThrow();
        configRepository.upsertCurrentConfig(
                JudgeProblemConfig.create(
                        problem.getId(),
                        current.getGeneratorLanguage(),
                        current.getGeneratorObjectKey(),
                        current.getGeneratorObjectHash(),
                        current.getPrimaryStandardLanguage(),
                        current.getBenchmarkRepeatTimes(),
                        current.getMarginMultiplier(),
                        current.getMinExtraMs(),
                        current.getRoundToMs(),
                        "READY"));
        return problem;
    }
}
