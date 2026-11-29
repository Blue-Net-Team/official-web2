package com.bluenet.web.api.dto.algorithm_problem;

import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AlgorithmProblemDTO(
        Long id,
        String title,
        Object content,
        AlgorithmProblemScope scope,
        Long sourceProblemId,
        String judgeStatus,
        long referenceCount,
        Long createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
