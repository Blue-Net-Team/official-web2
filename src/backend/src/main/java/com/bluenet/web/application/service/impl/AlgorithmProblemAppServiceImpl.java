package com.bluenet.web.application.service.impl;

import com.bluenet.web.application.command.algorithm_problem.AlgorithmProblemCommands;
import com.bluenet.web.application.command.judge.JudgeProblemConfigCommands;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemResult;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemUsageResult;
import com.bluenet.web.application.result.judge.JudgeProblemConfigResult;
import com.bluenet.web.application.service.AlgorithmProblemAppService;
import com.bluenet.web.application.service.JudgeProblemConfigAdminService;
import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.exception.DataNotFound;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.policy.AlgorithmProblemPolicy;
import com.bluenet.web.domain.repository.AlgorithmJudgeCaseResultRepository;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeSubmissionRepository;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.domain.repository.JudgeProblemConfigRepository;
import com.bluenet.web.infrastructure.storage.JudgeAssetStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlgorithmProblemAppServiceImpl implements AlgorithmProblemAppService {
    private final AlgorithmProblemRepository problemRepository;
    private final JudgeProblemConfigRepository configRepository;
    private final JudgeProblemConfigAdminService configAdminService;
    private final JudgeAssetStorage assetStorage;
    private final AlgorithmProblemPolicy problemPolicy;
    private final AlgorithmJudgeJobRepository judgeJobRepository;
    private final AlgorithmJudgeCaseResultRepository caseResultRepository;
    private final AlgorithmPracticeSubmissionRepository practiceSubmissionRepository;

    @Override
    public Page<AlgorithmProblemResult> listBank(String keyword, String judgeStatus, Pageable pageable) {
        return problemRepository.findBankProblems(keyword, judgeStatus, pageable).map(this::toResult);
    }

    @Override
    public AlgorithmProblemResult get(Long id) {
        return toResult(findProblem(id));
    }

    @Override
    @Transactional
    public AlgorithmProblemResult create(Long userId, AlgorithmProblemCommands.CreateCommand command) {
        AlgorithmProblemScope scope = command.scope() == null ? AlgorithmProblemScope.PRIVATE : command.scope();
        AlgorithmProblem problem = AlgorithmProblem.create(command.title(), command.content(), scope, null, userId);
        problemRepository.save(problem);
        return toResult(problem);
    }

    @Override
    @Transactional
    public AlgorithmProblemResult update(Long id, AlgorithmProblemCommands.UpdateCommand command) {
        AlgorithmProblem problem = findProblemForUpdate(id);
        problemPolicy.assertEditable(problem, currentStatus(id), problemRepository.countReferences(id));
        problem.updateContent(command.title(), command.content());
        problemRepository.save(problem);
        return toResult(problem);
    }

    @Override
    @Transactional
    public AlgorithmProblemResult changeScope(Long id, AlgorithmProblemScope scope) {
        AlgorithmProblem problem = findProblemForUpdate(id);
        problem.changeScope(scope);
        problemRepository.save(problem);
        return toResult(problem);
    }

    @Override
    @Transactional
    public AlgorithmProblemResult fork(Long userId, Long id, AlgorithmProblemScope scope) {
        AlgorithmProblem source = findProblem(id);
        AlgorithmProblem fork = source.fork(scope == null ? AlgorithmProblemScope.PRIVATE : scope, userId);
        problemRepository.save(fork);
        try {
            copyJudgeSource(id, fork.getId());
            return toResult(fork);
        } catch (RuntimeException | Error ex) {
            assetStorage.deleteByPrefix("problems/" + fork.getId() + "/current/");
            throw ex;
        }
    }

    @Override
    public List<AlgorithmProblemUsageResult> listUsages(Long id) {
        findProblem(id);
        return problemRepository.findReferences(id)
                .stream()
                .map(
                        question -> new AlgorithmProblemUsageResult(
                                question.getId(), question.getAssessmentTimeId(), question.getQuestionNo(),
                                question.getScore()))
                .toList();
    }

    @Override
    @Transactional
    public void delete(Long id) {
        AlgorithmProblem problem = findProblemForUpdate(id);
        long references = problemRepository.countReferences(id);
        problemPolicy.assertDeletable(problem, references);
        if (judgeJobRepository.existsActivePracticeByProblemId(id)) {
            throw new DataConflict("该题存在正在执行的练习任务，请等待任务完成后再删除");
        }
        caseResultRepository.deleteByJudgeJobIds(judgeJobRepository.findPracticeIdsByProblemId(id));
        judgeJobRepository.deletePracticeByProblemId(id);
        practiceSubmissionRepository.deleteByProblemId(id);
        assetStorage.deleteByPrefix("problems/" + id + "/current/");
        configRepository.deleteByProblemId(id);
        problemRepository.deleteById(id);
    }

    private void copyJudgeSource(Long sourceProblemId, Long targetProblemId) {
        JudgeProblemConfigResult source = configAdminService.findByProblemId(sourceProblemId).orElse(null);
        if (source == null) {
            return;
        }
        if (source.generatorSource() == null || source.generatorSource().isBlank()
                || source.standardSolutions() == null || source.standardSolutions().isEmpty()
                || source.standardSolutions()
                        .stream()
                        .anyMatch(solution -> solution.source() == null || solution.source().isBlank())) {
            throw new IllegalStateException("源算法题判题源码缺失，无法派生");
        }
        List<JudgeProblemConfigCommands.StandardSolutionCommand> solutions = source.standardSolutions()
                .stream()
                .map(
                        solution -> new JudgeProblemConfigCommands.StandardSolutionCommand(
                                solution.language(), solution.source(), solution.primarySolution()))
                .toList();
        List<JudgeProblemConfigCommands.TestcaseConfigCommand> testcases = source.testcases()
                .stream()
                .map(
                        testcase -> new JudgeProblemConfigCommands.TestcaseConfigCommand(
                                testcase.caseNo(), testcase.category(), testcase.generatorArgs(), testcase.weight(),
                                testcase.hidden(), testcase.sample(), testcase.description()))
                .toList();
        configAdminService.upsert(
                targetProblemId,
                new JudgeProblemConfigCommands.UpsertCommand(
                        source.generatorLanguage(), source.generatorSource(), source.primaryStandardLanguage(),
                        source.benchmarkRepeatTimes(), BigDecimal.valueOf(source.marginMultiplier()),
                        source.minExtraMs(),
                        source.roundToMs(), solutions, testcases));
    }

    private AlgorithmProblem findProblem(Long id) {
        return problemRepository.findById(id).orElseThrow(() -> new DataNotFound("算法题不存在，ID: " + id));
    }

    private AlgorithmProblem findProblemForUpdate(Long id) {
        return problemRepository.findByIdForUpdate(id).orElseThrow(() -> new DataNotFound("算法题不存在，ID: " + id));
    }

    private String currentStatus(Long id) {
        return configRepository.findByProblemId(id).map(config -> config.getStatus()).orElse("DRAFT");
    }

    private AlgorithmProblemResult toResult(AlgorithmProblem problem) {
        return new AlgorithmProblemResult(
                problem.getId(), problem.getTitle(), problem.getContent(), problem.getScope(),
                problem.getSourceProblemId(), problem.judgeStatus(currentStatus(problem.getId())),
                problemRepository.countReferences(problem.getId()), problem.getCreatedBy(),
                problem.getCreatedAt(), problem.getUpdatedAt());
    }
}
