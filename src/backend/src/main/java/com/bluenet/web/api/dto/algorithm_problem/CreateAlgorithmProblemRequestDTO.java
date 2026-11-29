package com.bluenet.web.api.dto.algorithm_problem;

import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateAlgorithmProblemRequestDTO {
    @NotBlank(message = "算法题标题不能为空")
    private String title;
    @NotNull(message = "算法题内容不能为空")
    private Object content;
    private AlgorithmProblemScope scope;
}
