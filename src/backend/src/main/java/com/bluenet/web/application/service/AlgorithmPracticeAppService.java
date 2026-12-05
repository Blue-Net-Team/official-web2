package com.bluenet.web.application.service;

import com.bluenet.web.application.command.algorithm_practice.AlgorithmPracticeCommands;
import com.bluenet.web.application.result.algorithm_practice.AlgorithmPracticeResult;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AlgorithmPracticeAppService {
    Page<AlgorithmPracticeResult.ProblemListItem> listProblems(
            String keyword, ProgrammingLanguage language, Pageable pageable);

    AlgorithmPracticeResult.ProblemDetail getProblem(Long problemId);

    AlgorithmPracticeResult.SubmitResult run(AlgorithmPracticeCommands.RunCommand command);

    AlgorithmPracticeResult.SubmitResult submit(AlgorithmPracticeCommands.SubmitCommand command);

    Page<AlgorithmPracticeResult.SubmissionSummary> listSubmissions(Long problemId, Pageable pageable);

    AlgorithmPracticeResult.SubmissionDetail getSubmission(Long submissionId);

    AlgorithmPracticeResult.PollResult getJob(Long jobId);
}
