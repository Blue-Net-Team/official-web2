package com.bluenet.web.application.result.algorithm_practice;

import com.bluenet.web.application.result.algorithm_judge.AlgorithmJudgeResult;
import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.JudgeJobStatus;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;

import java.time.LocalDateTime;
import java.util.List;

public final class AlgorithmPracticeResult {
    private AlgorithmPracticeResult() {
    }

    public record ProblemListItem(
            Long id, String title, List<String> languages, PracticeProgressStatus progress,
            LocalDateTime firstAcceptedAt, Long latestSubmissionId, JudgeCaseStatus latestResultCode,
            LocalDateTime updatedAt) {
    }

    public record LanguageLimit(
            String language, Integer timeLimitMs, Integer memoryLimitKb, Integer outputLimitKb) {
    }

    public record ProblemDetail(Long id, String title, AlgorithmContent content, List<LanguageLimit> languageLimits) {
    }

    public record SubmitResult(
            Long submissionId, Long judgeJobId, AlgorithmTestcaseType testcaseType, JudgeJobStatus status) {
    }

    public record SubmissionSummary(
            Long id, Long problemId, ProgrammingLanguage language, JudgeJobStatus status,
            JudgeCaseStatus resultCode, Integer acceptedCount, Integer testcaseCount,
            Integer maxTimeUsedMs, Integer maxMemoryUsedKb, String statusMessage,
            LocalDateTime judgedAt, LocalDateTime createdAt) {
    }

    public record SubmissionDetail(SubmissionSummary submission, String sourceCode,
            List<AlgorithmJudgeResult.CaseResult> caseResults) {
    }

    public record PollResult(
            Long judgeJobId, AlgorithmTestcaseType testcaseType, JudgeJobStatus status,
            String statusMessage, List<AlgorithmJudgeResult.CaseResult> caseResults,
            SubmissionSummary submission) {
    }
}
