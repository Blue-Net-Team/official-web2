package com.bluenet.web.api.converter.algorithm_problem;

import com.bluenet.web.api.dto.algorithm_problem.AlgorithmProblemDTO;
import com.bluenet.web.api.dto.algorithm_problem.AlgorithmProblemUsageDTO;
import com.bluenet.web.api.dto.algorithm_problem.CreateAlgorithmProblemRequestDTO;
import com.bluenet.web.api.dto.algorithm_problem.UpdateAlgorithmProblemRequestDTO;
import com.bluenet.web.application.command.algorithm_problem.AlgorithmProblemCommands;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemResult;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemUsageResult;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AlgorithmProblemConverter {
    private final ObjectMapper objectMapper;

    public AlgorithmProblemCommands.CreateCommand toCreateCommand(CreateAlgorithmProblemRequestDTO request) {
        return new AlgorithmProblemCommands.CreateCommand(
                request.getTitle(), objectMapper.convertValue(request.getContent(), AlgorithmContent.class),
                request.getScope());
    }

    public AlgorithmProblemCommands.UpdateCommand toUpdateCommand(UpdateAlgorithmProblemRequestDTO request) {
        return new AlgorithmProblemCommands.UpdateCommand(
                request.getTitle(), objectMapper.convertValue(request.getContent(), AlgorithmContent.class));
    }

    public AlgorithmProblemDTO toDTO(AlgorithmProblemResult result) {
        return AlgorithmProblemDTO.builder()
                .id(result.id())
                .title(result.title())
                .content(result.content())
                .scope(result.scope())
                .sourceProblemId(result.sourceProblemId())
                .judgeStatus(result.judgeStatus())
                .referenceCount(result.referenceCount())
                .createdBy(result.createdBy())
                .createdAt(result.createdAt())
                .updatedAt(result.updatedAt())
                .build();
    }

    public AlgorithmProblemUsageDTO toDTO(AlgorithmProblemUsageResult result) {
        return new AlgorithmProblemUsageDTO(
                result.questionId(), result.assessmentTimeId(), result.questionNo(), result.score());
    }
}
