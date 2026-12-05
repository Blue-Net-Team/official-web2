package com.bluenet.web.api.converter.algorithm_practice;

import com.bluenet.web.api.dto.algorithm_judge.JudgeCaseResultDTO;
import com.bluenet.web.api.dto.algorithm_practice.AlgorithmPracticeDTO;
import com.bluenet.web.application.command.algorithm_practice.AlgorithmPracticeCommands;
import com.bluenet.web.application.result.algorithm_judge.AlgorithmJudgeResult;
import com.bluenet.web.application.result.algorithm_practice.AlgorithmPracticeResult;
import com.bluenet.web.api.dto.algorithm_practice.AlgorithmPracticeRunRequestDTO;
import com.bluenet.web.api.dto.algorithm_practice.AlgorithmPracticeSubmitRequestDTO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AlgorithmPracticeConverter {
    public AlgorithmPracticeCommands.RunCommand toRunCommand(Long problemId, AlgorithmPracticeRunRequestDTO request) {
        return new AlgorithmPracticeCommands.RunCommand(
                problemId, request.language(), request.sourceCode(), request.testcaseType(), request.customInput());
    }

    public AlgorithmPracticeCommands.SubmitCommand toSubmitCommand(
            Long problemId, AlgorithmPracticeSubmitRequestDTO request) {
        return new AlgorithmPracticeCommands.SubmitCommand(problemId, request.language(), request.sourceCode());
    }

    public AlgorithmPracticeDTO.ProblemItem toDTO(AlgorithmPracticeResult.ProblemListItem result) {
        return new AlgorithmPracticeDTO.ProblemItem(
                result.id(), result.title(), result.languages(), result.progress(), result.firstAcceptedAt(),
                result.latestSubmissionId(), result.latestResultCode(), result.updatedAt());
    }

    public AlgorithmPracticeDTO.ProblemDetail toDTO(AlgorithmPracticeResult.ProblemDetail result) {
        return new AlgorithmPracticeDTO.ProblemDetail(
                result.id(), result.title(), result.content(), result.languageLimits()
                        .stream()
                        .map(
                                limit -> new AlgorithmPracticeDTO.LanguageLimit(
                                        limit.language(), limit.timeLimitMs(), limit.memoryLimitKb(),
                                        limit.outputLimitKb()))
                        .toList());
    }

    public AlgorithmPracticeDTO.SubmitResponse toDTO(AlgorithmPracticeResult.SubmitResult result) {
        return new AlgorithmPracticeDTO.SubmitResponse(
                result.submissionId(), result.judgeJobId(), result.testcaseType(), result.status());
    }

    public AlgorithmPracticeDTO.SubmissionSummary toDTO(AlgorithmPracticeResult.SubmissionSummary result) {
        return new AlgorithmPracticeDTO.SubmissionSummary(
                result.id(), result.problemId(), result.language(), result.status(), result.resultCode(),
                result.acceptedCount(), result.testcaseCount(), result.maxTimeUsedMs(), result.maxMemoryUsedKb(),
                result.statusMessage(), result.judgedAt(), result.createdAt());
    }

    public AlgorithmPracticeDTO.SubmissionDetail toDTO(AlgorithmPracticeResult.SubmissionDetail result) {
        return new AlgorithmPracticeDTO.SubmissionDetail(
                toDTO(result.submission()), result.sourceCode(), toCaseDTOs(result.caseResults()));
    }

    public AlgorithmPracticeDTO.PollResponse toDTO(AlgorithmPracticeResult.PollResult result) {
        return new AlgorithmPracticeDTO.PollResponse(
                result.judgeJobId(), result.testcaseType(), result.status(), result.statusMessage(),
                toCaseDTOs(result.caseResults()), result.submission() == null ? null : toDTO(result.submission()));
    }

    private List<JudgeCaseResultDTO> toCaseDTOs(List<AlgorithmJudgeResult.CaseResult> results) {
        if (results == null)
            return List.of();
        return results.stream()
                .map(
                        result -> JudgeCaseResultDTO.builder()
                                .caseNo(result.caseNo())
                                .testcaseType(result.testcaseType())
                                .status(result.status())
                                .input(result.input())
                                .expectedOutput(result.expectedOutput())
                                .actualOutput(result.actualOutput())
                                .stdout(result.stdout())
                                .stderr(result.stderr())
                                .timeUsedMs(result.timeUsedMs())
                                .memoryUsedKb(result.memoryUsedKb())
                                .message(result.message())
                                .build())
                .toList();
    }
}
