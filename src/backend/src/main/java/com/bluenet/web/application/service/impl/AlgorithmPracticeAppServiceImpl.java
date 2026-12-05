package com.bluenet.web.application.service.impl;

import com.bluenet.web.application.command.algorithm_practice.AlgorithmPracticeCommands;
import com.bluenet.web.application.result.algorithm_judge.AlgorithmJudgeResult;
import com.bluenet.web.application.result.algorithm_practice.AlgorithmPracticeResult;
import com.bluenet.web.application.service.AlgorithmPracticeAppService;
import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.exception.DataNotFound;
import com.bluenet.web.domain.exception.Forbidden;
import com.bluenet.web.domain.model.entity.AlgorithmJudgeCaseResult;
import com.bluenet.web.domain.model.entity.AlgorithmJudgeJob;
import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.User;
import com.bluenet.web.domain.model.enumerate.AlgorithmJudgeScene;
import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.JudgeJobStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.policy.AlgorithmPracticeAccessPolicy;
import com.bluenet.web.domain.model.vo.practice.AlgorithmPracticeProblemEntry;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import com.bluenet.web.domain.repository.AlgorithmJudgeCaseResultRepository;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeQueryRepository;
import com.bluenet.web.domain.repository.AlgorithmPracticeSubmissionRepository;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.domain.repository.JudgeLanguageLimitRepository;
import com.bluenet.web.domain.repository.JudgeProblemConfigRepository;
import com.bluenet.web.infrastructure.adapter.LoginContext;
import com.bluenet.web.infrastructure.judge.AlgorithmJudgeJobPublisher;
import com.bluenet.web.infrastructure.judge.AlgorithmPracticeAbuseGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AlgorithmPracticeAppServiceImpl implements AlgorithmPracticeAppService {
    private final AlgorithmProblemRepository problemRepository;
    private final JudgeProblemConfigRepository configRepository;
    private final JudgeLanguageLimitRepository languageLimitRepository;
    private final AlgorithmPracticeQueryRepository queryRepository;
    private final AlgorithmPracticeSubmissionRepository submissionRepository;
    private final AlgorithmJudgeJobRepository jobRepository;
    private final AlgorithmJudgeCaseResultRepository caseResultRepository;
    private final AlgorithmPracticeAccessPolicy accessPolicy;
    private final AlgorithmPracticeAbuseGuard abuseGuard;
    private final AlgorithmJudgeJobPublisher jobPublisher;

    @Override
    public Page<AlgorithmPracticeResult.ProblemListItem> listProblems(
            String keyword, ProgrammingLanguage language, Pageable pageable) {
        User user = currentUser();
        return queryRepository.findVisibleProblems(user.getId(), keyword, language, pageable).map(this::toListItem);
    }

    @Override
    public AlgorithmPracticeResult.ProblemDetail getProblem(Long problemId) {
        currentUser();
        AlgorithmProblem problem = visibleProblem(problemId, false);
        AlgorithmContent content = problem.getContent().deepCopy();
        content.sanitizeForUser();
        List<AlgorithmPracticeResult.LanguageLimit> limits = languageLimitRepository.findByProblemId(problemId)
                .stream()
                .filter(limit -> Boolean.TRUE.equals(limit.getConfirmed()))
                .map(
                        limit -> new AlgorithmPracticeResult.LanguageLimit(
                                limit.getLanguage(), limit.getTimeLimitMs(), limit.getMemoryLimitKb(),
                                limit.getOutputLimitKb()))
                .toList();
        return new AlgorithmPracticeResult.ProblemDetail(problem.getId(), problem.getTitle(), content, limits);
    }

    @Override
    @Transactional
    public AlgorithmPracticeResult.SubmitResult run(AlgorithmPracticeCommands.RunCommand command) {
        User user = currentUser();
        abuseGuard.validateRequest(command.sourceCode(), command.customInput());
        abuseGuard.checkAllowed(user.getId(), false);
        AlgorithmProblem problem = visibleProblem(command.problemId(), true);
        AlgorithmContent content = problem.getContent();
        validateLanguage(content, command.language());
        AlgorithmTestcaseType type = command.testcaseType() == null
                ? AlgorithmTestcaseType.DEFAULT_RUN
                : command.testcaseType();
        if (type == AlgorithmTestcaseType.FORMAL) {
            throw new BadRequest("调试运行不能使用正式判题用例");
        }
        if (type == AlgorithmTestcaseType.DEFAULT_RUN
                && (content.getRunTestCases() == null || content.getRunTestCases().isEmpty())
                && (content.getExamples() == null || content.getExamples().isEmpty())) {
            throw new BadRequest("题目未配置默认运行用例或题面样例");
        }
        AlgorithmJudgeJob job = AlgorithmJudgeJob.createPractice(
                problem.getId(),
                null,
                user.getId(),
                command.language(),
                command.sourceCode(),
                type,
                command.customInput());
        jobRepository.save(job);
        jobPublisher.publishPractice(job.getId(), type);
        return new AlgorithmPracticeResult.SubmitResult(null, job.getId(), type, job.getStatus());
    }

    @Override
    @Transactional
    public AlgorithmPracticeResult.SubmitResult submit(AlgorithmPracticeCommands.SubmitCommand command) {
        User user = currentUser();
        abuseGuard.validateRequest(command.sourceCode(), null);
        abuseGuard.checkAllowed(user.getId(), true);
        AlgorithmProblem problem = visibleProblem(command.problemId(), true);
        validateLanguage(problem.getContent(), command.language());
        if (!languageLimitRepository.existsConfirmedByProblemIdAndLanguage(
                problem.getId(),
                command.language().getValue())) {
            throw new BadRequest("该题当前语言尚未确认正式判题资源限制：" + command.language().getValue());
        }
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                user.getId(),
                problem.getId(),
                command.language(),
                command.sourceCode());
        submissionRepository.save(submission);
        AlgorithmJudgeJob job = AlgorithmJudgeJob.createPractice(
                problem.getId(),
                submission.getId(),
                user.getId(),
                command.language(),
                command.sourceCode(),
                AlgorithmTestcaseType.FORMAL,
                null);
        jobRepository.save(job);
        jobPublisher.publishPractice(job.getId(), AlgorithmTestcaseType.FORMAL);
        return new AlgorithmPracticeResult.SubmitResult(
                submission.getId(), job.getId(), AlgorithmTestcaseType.FORMAL, job.getStatus());
    }

    @Override
    public Page<AlgorithmPracticeResult.SubmissionSummary> listSubmissions(Long problemId, Pageable pageable) {
        User user = currentUser();
        visibleProblem(problemId, false);
        return submissionRepository.findByUserIdAndProblemId(user.getId(), problemId, pageable).map(this::toSummary);
    }

    @Override
    public AlgorithmPracticeResult.SubmissionDetail getSubmission(Long submissionId) {
        User user = currentUser();
        AlgorithmPracticeSubmission submission = ownedSubmission(submissionId, user);
        visibleProblem(submission.getProblemId(), false);
        List<AlgorithmJudgeResult.CaseResult> cases = jobRepository.findByPracticeSubmissionId(submissionId)
                .filter(job -> job.getStatus() == JudgeJobStatus.SUCCEEDED)
                .map(job -> visibleCases(job).stream().toList())
                .orElse(List.of());
        return new AlgorithmPracticeResult.SubmissionDetail(toSummary(submission), submission.getSourceCode(), cases);
    }

    @Override
    public AlgorithmPracticeResult.PollResult getJob(Long jobId) {
        User user = currentUser();
        AlgorithmJudgeJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new DataNotFound("练习判题任务不存在"));
        if (job.getScene() != AlgorithmJudgeScene.PRACTICE || !user.getId().equals(job.getUserId())) {
            throw new Forbidden("无权查看该练习判题任务");
        }
        visibleProblem(job.getProblemId(), false);
        AlgorithmPracticeSubmission submission = job.getPracticeSubmissionId() == null
                ? null
                : submissionRepository.findById(job.getPracticeSubmissionId()).orElse(null);
        return new AlgorithmPracticeResult.PollResult(
                job.getId(), job.getTestcaseType(), job.getStatus(), job.getStatusMessage(),
                job.getStatus() == JudgeJobStatus.SUCCEEDED ? visibleCases(job) : List.of(),
                submission == null ? null : toSummary(submission));
    }

    private AlgorithmProblem visibleProblem(Long problemId, boolean forUpdate) {
        AlgorithmProblem problem = (forUpdate
                ? problemRepository.findByIdForUpdate(problemId)
                : problemRepository.findById(problemId))
                        .orElseThrow(() -> new DataNotFound("算法题不存在"));
        accessPolicy.assertVisible(problem, currentStatus(problemId));
        return problem;
    }

    private String currentStatus(Long problemId) {
        return configRepository.findByProblemId(problemId).map(config -> config.getStatus()).orElse("DRAFT");
    }

    private AlgorithmPracticeSubmission ownedSubmission(Long submissionId, User user) {
        AlgorithmPracticeSubmission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new DataNotFound("练习提交不存在"));
        if (!user.getId().equals(submission.getUserId())) {
            throw new Forbidden("无权查看该练习提交");
        }
        return submission;
    }

    private void validateLanguage(AlgorithmContent content, ProgrammingLanguage language) {
        if (language == null || content.getStarterCode() == null
                || !content.getStarterCode().containsKey(language.getValue())) {
            throw new BadRequest("该题不支持提交语言：" + (language == null ? "null" : language.getValue()));
        }
    }

    private User currentUser() {
        User user = LoginContext.getCurrentUser();
        if (user == null)
            throw new SecurityException("未登录");
        return user;
    }

    private AlgorithmPracticeResult.ProblemListItem toListItem(AlgorithmPracticeProblemEntry entry) {
        return new AlgorithmPracticeResult.ProblemListItem(
                entry.id(), entry.title(), entry.languages(), entry.progress(), entry.firstAcceptedAt(),
                entry.latestSubmissionId(), entry.latestResultCode(), entry.updatedAt());
    }

    private AlgorithmPracticeResult.SubmissionSummary toSummary(AlgorithmPracticeSubmission submission) {
        return new AlgorithmPracticeResult.SubmissionSummary(
                submission.getId(), submission.getProblemId(), submission.getLanguage(), submission.getStatus(),
                submission.getResultCode(), submission.getAcceptedCount(), submission.getTestcaseCount(),
                submission.getMaxTimeUsedMs(), submission.getMaxMemoryUsedKb(), submission.getStatusMessage(),
                submission.getJudgedAt(), submission.getCreatedAt());
    }

    private List<AlgorithmJudgeResult.CaseResult> visibleCases(AlgorithmJudgeJob job) {
        return caseResultRepository.findByJudgeJobId(job.getId())
                .stream()
                .filter(result -> Boolean.TRUE.equals(result.getVisibleToCandidate()))
                .filter(
                        result -> job.getTestcaseType() != AlgorithmTestcaseType.FORMAL
                                || result.getStatus() != JudgeCaseStatus.AC)
                .map(this::toCaseResult)
                .toList();
    }

    private AlgorithmJudgeResult.CaseResult toCaseResult(AlgorithmJudgeCaseResult result) {
        return new AlgorithmJudgeResult.CaseResult(
                result.getCaseNo(), result.getTestcaseType(), result.getStatus(), result.getInput(),
                result.getExpectedOutput(), result.getActualOutput(), result.getStdout(), result.getStderr(),
                result.getTimeUsedMs(), result.getMemoryUsedKb(), result.getMessage());
    }
}
