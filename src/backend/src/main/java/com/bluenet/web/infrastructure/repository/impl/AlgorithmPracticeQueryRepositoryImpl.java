package com.bluenet.web.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.vo.practice.AlgorithmPracticeProblemEntry;
import com.bluenet.web.domain.repository.AlgorithmPracticeQueryRepository;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmPracticeProblemDO;
import com.bluenet.web.infrastructure.repository.mapper.AlgorithmPracticeQueryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class AlgorithmPracticeQueryRepositoryImpl implements AlgorithmPracticeQueryRepository {
    private final AlgorithmPracticeQueryMapper mapper;

    @Override
    public Page<AlgorithmPracticeProblemEntry> findVisibleProblems(
            Long userId, String keyword, ProgrammingLanguage language, Pageable pageable) {
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<AlgorithmPracticeProblemDO>(
                pageable.getPageNumber() + 1, pageable.getPageSize());
        IPage<AlgorithmPracticeProblemDO> result = mapper.selectPracticeProblems(
                page,
                userId,
                keyword,
                language == null ? null : language.getValue());
        List<AlgorithmPracticeProblemEntry> content = result.getRecords().stream().map(this::toEntry).toList();
        return new PageImpl<>(content, pageable, result.getTotal());
    }

    private AlgorithmPracticeProblemEntry toEntry(AlgorithmPracticeProblemDO data) {
        long submissions = data.getSubmissionCount() == null ? 0 : data.getSubmissionCount();
        PracticeProgressStatus progress = submissions == 0
                ? PracticeProgressStatus.NOT_SUBMITTED
                : data.getFirstAcceptedAt() != null
                        ? PracticeProgressStatus.ACCEPTED
                        : PracticeProgressStatus.ATTEMPTED;
        List<String> languages = data.getLanguages() == null || data.getLanguages().isBlank()
                ? List.of()
                : Arrays.asList(data.getLanguages().split(","));
        return new AlgorithmPracticeProblemEntry(
                data.getId(), data.getTitle(), languages, progress, data.getFirstAcceptedAt(),
                data.getLatestSubmissionId(), data.getLatestResultCode(), data.getUpdatedAt());
    }
}
