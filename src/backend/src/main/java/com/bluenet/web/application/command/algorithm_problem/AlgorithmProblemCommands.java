package com.bluenet.web.application.command.algorithm_problem;

import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;

public final class AlgorithmProblemCommands {
    private AlgorithmProblemCommands() {
    }

    public record CreateCommand(String title, AlgorithmContent content, AlgorithmProblemScope scope) {
    }

    public record UpdateCommand(String title, AlgorithmContent content) {
    }
}
