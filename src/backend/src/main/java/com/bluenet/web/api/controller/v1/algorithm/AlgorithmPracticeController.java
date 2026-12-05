package com.bluenet.web.api.controller.v1.algorithm;

import com.bluenet.web.api.converter.algorithm_practice.AlgorithmPracticeConverter;
import com.bluenet.web.api.dto.algorithm_practice.AlgorithmPracticeDTO;
import com.bluenet.web.api.dto.algorithm_practice.AlgorithmPracticeRunRequestDTO;
import com.bluenet.web.api.dto.algorithm_practice.AlgorithmPracticeSubmitRequestDTO;
import com.bluenet.web.application.service.AlgorithmPracticeAppService;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import io.github.ivencn.infra.security.annotation.RequiresPermission;
import io.github.ivencn.infra.security.principal.AccessLevel;
import io.github.ivencn.infra.web.response.PageDTO;
import io.github.ivencn.infra.web.response.ResponseMessage;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "算法题库练习")
@RestController
@RequestMapping("/api/v1/algorithm-practice")
@RequiredArgsConstructor
public class AlgorithmPracticeController {
    private final AlgorithmPracticeAppService service;
    private final AlgorithmPracticeConverter converter;

    @GetMapping("/problems")
    @RequiresPermission(name = "浏览练习算法题库", value = "algorithm-practice:list", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<PageDTO<AlgorithmPracticeDTO.ProblemItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ProgrammingLanguage language,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return ResponseMessage.success(
                PageDTO.from(
                        service.listProblems(keyword, language, PageRequest.of(page, size)).map(converter::toDTO)));
    }

    @GetMapping("/problems/{problemId}")
    @RequiresPermission(name = "查看练习算法题", value = "algorithm-practice:read", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<AlgorithmPracticeDTO.ProblemDetail> getProblem(@PathVariable Long problemId) {
        return ResponseMessage.success(converter.toDTO(service.getProblem(problemId)));
    }

    @PostMapping("/problems/{problemId}/run")
    @RequiresPermission(name = "调试练习代码", value = "algorithm-practice:run", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<AlgorithmPracticeDTO.SubmitResponse> run(
            @PathVariable Long problemId, @Valid @RequestBody AlgorithmPracticeRunRequestDTO request) {
        return ResponseMessage.success(converter.toDTO(service.run(converter.toRunCommand(problemId, request))));
    }

    @PostMapping("/problems/{problemId}/submissions")
    @RequiresPermission(name = "提交练习代码", value = "algorithm-practice:submit", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<AlgorithmPracticeDTO.SubmitResponse> submit(
            @PathVariable Long problemId, @Valid @RequestBody AlgorithmPracticeSubmitRequestDTO request) {
        return ResponseMessage.success(converter.toDTO(service.submit(converter.toSubmitCommand(problemId, request))));
    }

    @GetMapping("/problems/{problemId}/submissions")
    @RequiresPermission(name = "查询练习提交历史", value = "algorithm-practice:history", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<PageDTO<AlgorithmPracticeDTO.SubmissionSummary>> history(
            @PathVariable Long problemId, @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return ResponseMessage.success(
                PageDTO.from(
                        service.listSubmissions(problemId, PageRequest.of(page, size)).map(converter::toDTO)));
    }

    @GetMapping("/submissions/{submissionId}")
    @RequiresPermission(name = "查看练习提交详情", value = "algorithm-practice:submission-read", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<AlgorithmPracticeDTO.SubmissionDetail> getSubmission(@PathVariable Long submissionId) {
        return ResponseMessage.success(converter.toDTO(service.getSubmission(submissionId)));
    }

    @GetMapping("/jobs/{jobId}")
    @RequiresPermission(name = "轮询练习判题任务", value = "algorithm-practice:job-poll", access = AccessLevel.AUTHENTICATED)
    public ResponseMessage<AlgorithmPracticeDTO.PollResponse> getJob(@PathVariable Long jobId) {
        return ResponseMessage.success(converter.toDTO(service.getJob(jobId)));
    }
}
