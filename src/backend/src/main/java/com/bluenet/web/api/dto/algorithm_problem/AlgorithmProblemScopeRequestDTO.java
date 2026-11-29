package com.bluenet.web.api.dto.algorithm_problem;

import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AlgorithmProblemScopeRequestDTO {
    @NotNull(message = "算法题归属范围不能为空")
    private AlgorithmProblemScope scope;
}
