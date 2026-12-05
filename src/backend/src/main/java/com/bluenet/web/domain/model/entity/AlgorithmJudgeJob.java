package com.bluenet.web.domain.model.entity;

import com.bluenet.web.domain.model.enumerate.AlgorithmJudgeScene;
import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.JudgeJobStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.util.TestcaseTextSanitizer;
import lombok.AccessLevel;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 考核与练习共用的异步算法判题执行任务。 */
@Data
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class AlgorithmJudgeJob {
    private Long id;
    private AlgorithmJudgeScene scene;
    private Long problemId;
    private Long practiceSubmissionId;
    private Long answerId;
    private Long questionId;
    private Long assessmentTimeId;
    private Long userId;
    private ProgrammingLanguage language;
    private String sourceCode;
    private AlgorithmTestcaseType testcaseType;
    private String customInput;
    private JudgeJobStatus status;
    private Integer retryCount;
    private Integer maxRetryCount;
    private String statusMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private AlgorithmJudgeJob(
            Long id, AlgorithmJudgeScene scene, Long problemId, Long practiceSubmissionId,
            Long answerId, Long questionId, Long assessmentTimeId, Long userId,
            ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType,
            String customInput, JudgeJobStatus status, Integer retryCount, Integer maxRetryCount,
            String statusMessage, LocalDateTime startedAt, LocalDateTime finishedAt,
            LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.scene = scene;
        this.problemId = problemId;
        this.practiceSubmissionId = practiceSubmissionId;
        this.answerId = answerId;
        this.questionId = questionId;
        this.assessmentTimeId = assessmentTimeId;
        this.userId = userId;
        this.language = language;
        this.sourceCode = sourceCode;
        this.testcaseType = testcaseType;
        this.customInput = customInput;
        this.status = status;
        this.retryCount = retryCount;
        this.maxRetryCount = maxRetryCount;
        this.statusMessage = statusMessage;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /** 兼容原有考核调用；新代码应使用 createAssessment 显式提供 problemId。 */
    public static AlgorithmJudgeJob create(
            Long answerId, Long questionId, Long assessmentTimeId, Long userId,
            ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType,
            String customInput) {
        return createAssessment(
                answerId,
                questionId,
                assessmentTimeId,
                null,
                userId,
                language,
                sourceCode,
                testcaseType,
                customInput,
                true);
    }

    public static AlgorithmJudgeJob createAssessment(
            Long answerId, Long questionId, Long assessmentTimeId, Long problemId, Long userId,
            ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType,
            String customInput) {
        return createAssessment(
                answerId,
                questionId,
                assessmentTimeId,
                problemId,
                userId,
                language,
                sourceCode,
                testcaseType,
                customInput,
                false);
    }

    private static AlgorithmJudgeJob createAssessment(
            Long answerId, Long questionId, Long assessmentTimeId, Long problemId, Long userId,
            ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType,
            String customInput, boolean legacy) {
        validateCommon(userId, language, sourceCode, testcaseType);
        if (questionId == null || assessmentTimeId == null) {
            throw new IllegalArgumentException("考核判题任务必须关联考核题和考核时间");
        }
        if (!legacy && problemId == null) {
            throw new IllegalArgumentException("考核判题任务必须关联算法题");
        }
        return pending(
                AlgorithmJudgeScene.ASSESSMENT,
                problemId,
                null,
                answerId,
                questionId,
                assessmentTimeId,
                userId,
                language,
                sourceCode,
                testcaseType,
                customInput);
    }

    public static AlgorithmJudgeJob createPractice(
            Long problemId, Long practiceSubmissionId, Long userId, ProgrammingLanguage language,
            String sourceCode, AlgorithmTestcaseType testcaseType, String customInput) {
        validateCommon(userId, language, sourceCode, testcaseType);
        if (problemId == null) {
            throw new IllegalArgumentException("练习判题任务必须关联算法题");
        }
        if (testcaseType == AlgorithmTestcaseType.FORMAL && practiceSubmissionId == null) {
            throw new IllegalArgumentException("正式练习任务必须关联练习提交");
        }
        if (testcaseType != AlgorithmTestcaseType.FORMAL && practiceSubmissionId != null) {
            throw new IllegalArgumentException("调试运行不能关联练习提交");
        }
        return pending(
                AlgorithmJudgeScene.PRACTICE,
                problemId,
                practiceSubmissionId,
                null,
                null,
                null,
                userId,
                language,
                sourceCode,
                testcaseType,
                customInput);
    }

    private static void validateCommon(
            Long userId, ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType) {
        if (userId == null) {
            throw new IllegalArgumentException("用户不能为空");
        }
        if (language == null) {
            throw new IllegalArgumentException("编程语言不能为空");
        }
        if (sourceCode == null || sourceCode.isBlank()) {
            throw new IllegalArgumentException("源代码不能为空");
        }
        if (testcaseType == null) {
            throw new IllegalArgumentException("判题用例类型不能为空");
        }
    }

    private static AlgorithmJudgeJob pending(
            AlgorithmJudgeScene scene, Long problemId, Long practiceSubmissionId, Long answerId,
            Long questionId, Long assessmentTimeId, Long userId, ProgrammingLanguage language,
            String sourceCode, AlgorithmTestcaseType testcaseType, String customInput) {
        return new AlgorithmJudgeJob(
                null, scene, problemId, practiceSubmissionId, answerId, questionId, assessmentTimeId,
                userId, language, sourceCode, testcaseType, TestcaseTextSanitizer.sanitize(customInput),
                JudgeJobStatus.PENDING, 0, 3, "等待判题", null, null, null, null);
    }

    /** 兼容旧考核存储转换。 */
    public static AlgorithmJudgeJob reconstruct(
            Long id, Long answerId, Long questionId, Long assessmentTimeId, Long userId,
            ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType,
            String customInput, JudgeJobStatus status, Integer retryCount, Integer maxRetryCount,
            String statusMessage, LocalDateTime startedAt, LocalDateTime finishedAt,
            LocalDateTime createdAt, LocalDateTime updatedAt) {
        return reconstruct(
                id,
                AlgorithmJudgeScene.ASSESSMENT,
                null,
                null,
                answerId,
                questionId,
                assessmentTimeId,
                userId,
                language,
                sourceCode,
                testcaseType,
                customInput,
                status,
                retryCount,
                maxRetryCount,
                statusMessage,
                startedAt,
                finishedAt,
                createdAt,
                updatedAt);
    }

    public static AlgorithmJudgeJob reconstruct(
            Long id, AlgorithmJudgeScene scene, Long problemId, Long practiceSubmissionId,
            Long answerId, Long questionId, Long assessmentTimeId, Long userId,
            ProgrammingLanguage language, String sourceCode, AlgorithmTestcaseType testcaseType,
            String customInput, JudgeJobStatus status, Integer retryCount, Integer maxRetryCount,
            String statusMessage, LocalDateTime startedAt, LocalDateTime finishedAt,
            LocalDateTime createdAt, LocalDateTime updatedAt) {
        return new AlgorithmJudgeJob(
                id, scene, problemId, practiceSubmissionId, answerId, questionId, assessmentTimeId,
                userId, language, sourceCode, testcaseType, customInput, status, retryCount, maxRetryCount,
                statusMessage, startedAt, finishedAt, createdAt, updatedAt);
    }

    public boolean isActive() {
        return status == JudgeJobStatus.PENDING || status == JudgeJobStatus.RUNNING
                || status == JudgeJobStatus.RETRYING;
    }

    public void markRunning() {
        status = JudgeJobStatus.RUNNING;
        startedAt = LocalDateTime.now();
        statusMessage = "正在判题";
    }

    public void markSucceeded() {
        status = JudgeJobStatus.SUCCEEDED;
        finishedAt = LocalDateTime.now();
        statusMessage = "判题完成";
    }

    public void markRetryableOrReview(String message) {
        int currentRetry = retryCount == null ? 0 : retryCount;
        int maxRetry = maxRetryCount == null ? 3 : maxRetryCount;
        retryCount = currentRetry + 1;
        status = currentRetry + 1 >= maxRetry
                ? JudgeJobStatus.FAILED_REVIEW_REQUIRED
                : JudgeJobStatus.RETRYING;
        statusMessage = message;
    }

    public void markReviewRequired(String message) {
        status = JudgeJobStatus.FAILED_REVIEW_REQUIRED;
        statusMessage = message;
    }
}
