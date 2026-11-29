package com.bluenet.web.application.result.algorithm_problem;

import java.math.BigDecimal;

public record AlgorithmProblemUsageResult(
        Long questionId,
        Long assessmentTimeId,
        Integer questionNo,
        BigDecimal score) {
}
