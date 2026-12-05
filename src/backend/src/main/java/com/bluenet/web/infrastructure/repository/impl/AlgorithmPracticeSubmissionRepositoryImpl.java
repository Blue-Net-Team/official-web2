package com.bluenet.web.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import com.bluenet.web.domain.repository.AlgorithmPracticeSubmissionRepository;
import com.bluenet.web.infrastructure.repository.converter.AlgorithmPracticeSubmissionRepositoryConverter;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmPracticeSubmissionDO;
import com.bluenet.web.infrastructure.repository.mapper.AlgorithmPracticeSubmissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AlgorithmPracticeSubmissionRepositoryImpl implements AlgorithmPracticeSubmissionRepository {
    private final AlgorithmPracticeSubmissionMapper mapper;
    private final AlgorithmPracticeSubmissionRepositoryConverter converter;

    @Override
    public void save(AlgorithmPracticeSubmission submission) {
        submission.setUpdatedAt(LocalDateTime.now());
        AlgorithmPracticeSubmissionDO data = converter.toDataObject(submission);
        if (data.getId() == null) {
            mapper.insert(data);
            submission.setId(data.getId());
            submission.setCreatedAt(data.getCreatedAt());
        } else {
            mapper.updateById(data);
        }
    }

    @Override
    public Optional<AlgorithmPracticeSubmission> findById(Long id) {
        return Optional.ofNullable(converter.toEntity(mapper.selectById(id)));
    }

    @Override
    public Page<AlgorithmPracticeSubmission> findByUserIdAndProblemId(
            Long userId, Long problemId, Pageable pageable) {
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<AlgorithmPracticeSubmissionDO>(
                pageable.getPageNumber() + 1, pageable.getPageSize());
        IPage<AlgorithmPracticeSubmissionDO> result = mapper.selectUserProblemHistory(page, userId, problemId);
        return new PageImpl<>(
                result.getRecords().stream().map(converter::toEntity).toList(), pageable, result.getTotal());
    }

    @Override
    public Optional<AlgorithmPracticeSubmission> findLatestByUserIdAndProblemIdAndLanguage(
            Long userId, Long problemId, String language) {
        return Optional.ofNullable(converter.toEntity(mapper.selectLatestByLanguage(userId, problemId, language)));
    }

    @Override
    public void deleteByProblemId(Long problemId) {
        mapper.deleteByProblemId(problemId);
    }
}
