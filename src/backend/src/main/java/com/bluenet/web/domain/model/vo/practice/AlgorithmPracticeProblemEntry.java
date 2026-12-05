package com.bluenet.web.domain.model.vo.practice;

import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;

import java.time.LocalDateTime;
import java.util.List;

/** 公共练习列表读模型，由单条分页 SQL 聚合题目和个人进度。 */
public record AlgorithmPracticeProblemEntry(
        Long id,
        String title,
        List<String> languages,
        PracticeProgressStatus progress,
        LocalDateTime firstAcceptedAt,
        Long latestSubmissionId,
        JudgeCaseStatus latestResultCode,
        LocalDateTime updatedAt) {
}
