package com.bluenet.web.application.service;

import com.bluenet.web.application.command.algorithm_problem.AlgorithmProblemCommands;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemResult;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemUsageResult;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AlgorithmProblemAppService {
    Page<AlgorithmProblemResult> listBank(String keyword, String judgeStatus, Pageable pageable);

    AlgorithmProblemResult get(Long id);

    AlgorithmProblemResult create(Long userId, AlgorithmProblemCommands.CreateCommand command);

    AlgorithmProblemResult update(Long id, AlgorithmProblemCommands.UpdateCommand command);

    AlgorithmProblemResult changeScope(Long id, AlgorithmProblemScope scope);

    AlgorithmProblemResult fork(Long userId, Long id, AlgorithmProblemScope scope);

    List<AlgorithmProblemUsageResult> listUsages(Long id);

    void delete(Long id);
}
