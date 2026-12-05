package com.bluenet.web.application.service.impl;

import com.bluenet.web.application.command.algorithm_problem.AlgorithmProblemCommands;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemResult;
import com.bluenet.web.application.service.JudgeProblemConfigAdminService;
import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.entity.AssessmentQuestion;
import com.bluenet.web.domain.model.entity.JudgeProblemConfig;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.policy.AlgorithmProblemPolicy;
import com.bluenet.web.domain.repository.AlgorithmJudgeCaseResultRepository;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeSubmissionRepository;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.domain.repository.JudgeProblemConfigRepository;
import com.bluenet.web.infrastructure.storage.JudgeAssetStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlgorithmProblemAppServiceImplTest {
    @Mock
    private AlgorithmProblemRepository problemRepository;
    @Mock
    private JudgeProblemConfigRepository configRepository;
    @Mock
    private JudgeProblemConfigAdminService configAdminService;
    @Mock
    private JudgeAssetStorage assetStorage;
    @Mock
    private AlgorithmJudgeJobRepository judgeJobRepository;
    @Mock
    private AlgorithmJudgeCaseResultRepository caseResultRepository;
    @Mock
    private AlgorithmPracticeSubmissionRepository practiceSubmissionRepository;

    private AlgorithmProblemAppServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AlgorithmProblemAppServiceImpl(
                problemRepository, configRepository, configAdminService, assetStorage, new AlgorithmProblemPolicy(),
                judgeJobRepository, caseResultRepository, practiceSubmissionRepository);
    }

    @Test
    void listBank_shouldCombineStatusAndReferenceCount() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.BANK);
        when(problemRepository.findBankProblems("sum", "READY", PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(problem), PageRequest.of(0, 10), 1));
        when(configRepository.findByProblemId(1L)).thenReturn(Optional.of(config("READY")));
        when(problemRepository.countReferences(1L)).thenReturn(2L);

        var page = service.listBank("sum", "READY", PageRequest.of(0, 10));

        assertThat(page.getContent()).singleElement().satisfies(result -> {
            assertThat(result.judgeStatus()).isEqualTo("READY");
            assertThat(result.referenceCount()).isEqualTo(2);
        });
    }

    @Test
    void create_shouldDefaultToPrivateScope() {
        service.create(
                7L,
                new AlgorithmProblemCommands.CreateCommand(
                        "A+B", AlgorithmProblemTest.validContent(), null));

        org.mockito.ArgumentCaptor<AlgorithmProblem> captor = org.mockito.ArgumentCaptor
                .forClass(AlgorithmProblem.class);
        verify(problemRepository).save(captor.capture());
        assertThat(captor.getValue().getScope()).isEqualTo(AlgorithmProblemScope.PRIVATE);
        assertThat(captor.getValue().getCreatedBy()).isEqualTo(7L);
    }

    @Test
    void update_shouldLockReadyReferencedProblem() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.BANK);
        when(problemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(problem));
        when(configRepository.findByProblemId(1L)).thenReturn(Optional.of(config("READY")));
        when(problemRepository.countReferences(1L)).thenReturn(1L);

        assertThatThrownBy(
                () -> service.update(
                        1L,
                        new AlgorithmProblemCommands.UpdateCommand(
                                "Changed", AlgorithmProblemTest.validContent())))
                                        .isInstanceOf(DataConflict.class);
        verify(problemRepository, never()).save(any());
    }

    @Test
    void changeScope_shouldBeAllowedForReadyReferencedProblem() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.PRIVATE);
        when(problemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(problem));

        AlgorithmProblemResult result = service.changeScope(1L, AlgorithmProblemScope.BANK);

        assertThat(result.scope()).isEqualTo(AlgorithmProblemScope.BANK);
        verify(problemRepository).save(problem);
    }

    @Test
    void listUsages_shouldReturnAssessmentMetadata() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.BANK);
        AssessmentQuestion reference = AssessmentQuestion
                .createAlgorithm(20L, 3, "A+B", 1L, null, new BigDecimal("15"));
        reference.setId(30L);
        when(problemRepository.findById(1L)).thenReturn(Optional.of(problem));
        when(problemRepository.findReferences(1L)).thenReturn(List.of(reference));

        assertThat(service.listUsages(1L)).singleElement().satisfies(usage -> {
            assertThat(usage.questionId()).isEqualTo(30L);
            assertThat(usage.assessmentTimeId()).isEqualTo(20L);
            assertThat(usage.questionNo()).isEqualTo(3);
        });
    }

    @Test
    void delete_shouldRejectReferencesAndCleanUnreferencedAssets() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.PRIVATE);
        when(problemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(problem));
        when(problemRepository.countReferences(1L)).thenReturn(0L, 1L);

        service.delete(1L);
        verify(assetStorage).deleteByPrefix("problems/1/current/");
        verify(caseResultRepository).deleteByJudgeJobIds(List.of());
        verify(judgeJobRepository).deletePracticeByProblemId(1L);
        verify(practiceSubmissionRepository).deleteByProblemId(1L);
        verify(configRepository).deleteByProblemId(1L);
        verify(problemRepository).deleteById(1L);

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(DataConflict.class);
    }

    @Test
    void delete_shouldRejectActivePracticeButAllowCompletedHistory() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.BANK);
        when(problemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(problem));
        when(problemRepository.countReferences(1L)).thenReturn(0L);
        when(judgeJobRepository.existsActivePracticeByProblemId(1L)).thenReturn(true, false);
        when(judgeJobRepository.findPracticeIdsByProblemId(1L)).thenReturn(List.of(9L));

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(DataConflict.class)
                .hasMessageContaining("练习任务");
        service.delete(1L);

        verify(caseResultRepository).deleteByJudgeJobIds(List.of(9L));
        verify(practiceSubmissionRepository).deleteByProblemId(1L);
    }

    private AlgorithmProblem problem(AlgorithmProblemScope scope) {
        return AlgorithmProblem.reconstruct(
                1L,
                "A+B",
                AlgorithmProblemTest.validContent(),
                scope,
                null,
                7L,
                null,
                null);
    }

    private JudgeProblemConfig config(String status) {
        return JudgeProblemConfig.create(
                1L,
                "python",
                "gen.py",
                "hash",
                "python",
                5,
                new BigDecimal("1.5"),
                50,
                50,
                status);
    }
}
