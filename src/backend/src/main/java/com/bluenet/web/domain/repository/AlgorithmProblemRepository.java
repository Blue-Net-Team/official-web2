package com.bluenet.web.domain.repository;

import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AssessmentQuestion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface AlgorithmProblemRepository {
    void save(AlgorithmProblem problem);

    Optional<AlgorithmProblem> findById(Long id);

    Optional<AlgorithmProblem> findByIdForUpdate(Long id);

    Page<AlgorithmProblem> findBankProblems(String keyword, String judgeStatus, Pageable pageable);

    List<AssessmentQuestion> findReferences(Long problemId);

    long countReferences(Long problemId);

    boolean existsById(Long id);

    void deleteById(Long id);
}
