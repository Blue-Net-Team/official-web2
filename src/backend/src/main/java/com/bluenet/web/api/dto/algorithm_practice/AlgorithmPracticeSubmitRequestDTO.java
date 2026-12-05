package com.bluenet.web.api.dto.algorithm_practice;

import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AlgorithmPracticeSubmitRequestDTO(
        @NotNull(message = "编程语言不能为空") ProgrammingLanguage language,
        @NotBlank(message = "源代码不能为空") String sourceCode) {
}
