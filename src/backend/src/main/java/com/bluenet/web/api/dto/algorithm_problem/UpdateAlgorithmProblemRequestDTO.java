package com.bluenet.web.api.dto.algorithm_problem;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateAlgorithmProblemRequestDTO {
    @NotBlank(message = "算法题标题不能为空")
    private String title;
    @NotNull(message = "算法题内容不能为空")
    private Object content;
}
