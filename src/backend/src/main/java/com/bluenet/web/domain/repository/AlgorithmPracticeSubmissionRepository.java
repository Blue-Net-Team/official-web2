package com.bluenet.web.domain.repository;

import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface AlgorithmPracticeSubmissionRepository {
    void save(AlgorithmPracticeSubmission submission);

    Optional<AlgorithmPracticeSubmission> findById(Long id);

    Page<AlgorithmPracticeSubmission> findByUserIdAndProblemId(Long userId, Long problemId, Pageable pageable);

    Optional<AlgorithmPracticeSubmission> findLatestByUserIdAndProblemIdAndLanguage(
            Long userId, Long problemId, String language);

    void deleteByProblemId(Long problemId);
}
