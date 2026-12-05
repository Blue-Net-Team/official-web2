package com.bluenet.web.domain.repository;

import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.vo.practice.AlgorithmPracticeProblemEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AlgorithmPracticeQueryRepository {
    Page<AlgorithmPracticeProblemEntry> findVisibleProblems(
            Long userId, String keyword, ProgrammingLanguage language, Pageable pageable);
}
