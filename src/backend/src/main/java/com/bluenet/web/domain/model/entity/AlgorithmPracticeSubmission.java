package com.bluenet.web.domain.model.entity;

import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.JudgeJobStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 一次独立的正式算法练习提交，不携带考核答案或分数。 */
@Data
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AlgorithmPracticeSubmission {
    private Long id;
    private Long userId;
    private Long problemId;
    private ProgrammingLanguage language;
    private String sourceCode;
    private JudgeJobStatus status;
    private JudgeCaseStatus resultCode;
    private Integer acceptedCount;
    private Integer testcaseCount;
    private Integer maxTimeUsedMs;
    private Integer maxMemoryUsedKb;
    private String statusMessage;
    private LocalDateTime judgedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AlgorithmPracticeSubmission create(
            Long userId, Long problemId, ProgrammingLanguage language, String sourceCode) {
        if (userId == null || problemId == null) {
            throw new IllegalArgumentException("练习提交必须关联用户和算法题");
        }
        if (language == null) {
            throw new IllegalArgumentException("编程语言不能为空");
        }
        if (sourceCode == null || sourceCode.isBlank()) {
            throw new IllegalArgumentException("源代码不能为空");
        }
        return new AlgorithmPracticeSubmission(
                null, userId, problemId, language, sourceCode, JudgeJobStatus.PENDING,
                null, 0, 0, null, null, "等待判题", null, null, null);
    }

    public static AlgorithmPracticeSubmission reconstruct(
            Long id, Long userId, Long problemId, ProgrammingLanguage language, String sourceCode,
            JudgeJobStatus status, JudgeCaseStatus resultCode, Integer acceptedCount, Integer testcaseCount,
            Integer maxTimeUsedMs, Integer maxMemoryUsedKb, String statusMessage, LocalDateTime judgedAt,
            LocalDateTime createdAt, LocalDateTime updatedAt) {
        return new AlgorithmPracticeSubmission(
                id, userId, problemId, language, sourceCode, status, resultCode, acceptedCount, testcaseCount,
                maxTimeUsedMs, maxMemoryUsedKb, statusMessage, judgedAt, createdAt, updatedAt);
    }

    public void markRunning() {
        status = JudgeJobStatus.RUNNING;
        statusMessage = "正在判题";
    }

    public void markSucceeded(
            JudgeCaseStatus resultCode, int acceptedCount, int testcaseCount,
            Integer maxTimeUsedMs, Integer maxMemoryUsedKb) {
        if (resultCode == null || acceptedCount < 0 || testcaseCount <= 0 || acceptedCount > testcaseCount) {
            throw new IllegalArgumentException("练习判题结果或用例数量无效");
        }
        if (resultCode == JudgeCaseStatus.AC && acceptedCount != testcaseCount) {
            throw new IllegalArgumentException("只有全部用例通过才能标记 AC");
        }
        this.resultCode = resultCode;
        this.acceptedCount = acceptedCount;
        this.testcaseCount = testcaseCount;
        this.maxTimeUsedMs = maxTimeUsedMs;
        this.maxMemoryUsedKb = maxMemoryUsedKb;
        status = JudgeJobStatus.SUCCEEDED;
        statusMessage = "判题完成";
        judgedAt = LocalDateTime.now();
    }

    public void markReviewRequired(String message) {
        status = JudgeJobStatus.FAILED_REVIEW_REQUIRED;
        statusMessage = message;
        resultCode = null;
        judgedAt = LocalDateTime.now();
    }
}
