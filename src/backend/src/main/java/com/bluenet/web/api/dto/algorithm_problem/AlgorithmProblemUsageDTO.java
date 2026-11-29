package com.bluenet.web.api.dto.algorithm_problem;

import java.math.BigDecimal;

public record AlgorithmProblemUsageDTO(
        Long questionId,
        Long assessmentTimeId,
        Integer questionNo,
        BigDecimal score) {
}
