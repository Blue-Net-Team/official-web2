package com.bluenet.web.application.result.algorithm_problem;

import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;

import java.time.LocalDateTime;

public record AlgorithmProblemResult(
        Long id,
        String title,
        AlgorithmContent content,
        AlgorithmProblemScope scope,
        Long sourceProblemId,
        String judgeStatus,
        long referenceCount,
        Long createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
