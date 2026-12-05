package com.bluenet.web.application.command.algorithm_practice;

import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;

public final class AlgorithmPracticeCommands {
    private AlgorithmPracticeCommands() {
    }

    public record RunCommand(
            Long problemId, ProgrammingLanguage language, String sourceCode,
            AlgorithmTestcaseType testcaseType, String customInput) {
    }

    public record SubmitCommand(Long problemId, ProgrammingLanguage language, String sourceCode) {
    }
}
