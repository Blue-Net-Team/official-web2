package com.bluenet.web.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AssessmentQuestion;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.infrastructure.repository.converter.AlgorithmProblemRepositoryConverter;
import com.bluenet.web.infrastructure.repository.converter.AssessmentQuestionRepositoryConverter;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmProblemDO;
import com.bluenet.web.infrastructure.repository.mapper.AlgorithmProblemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AlgorithmProblemRepositoryImpl implements AlgorithmProblemRepository {
    private final AlgorithmProblemMapper algorithmProblemMapper;
    private final AlgorithmProblemRepositoryConverter problemConverter;
    private final AssessmentQuestionRepositoryConverter questionConverter;

    @Override
    public void save(AlgorithmProblem problem) {
        AlgorithmProblemDO dataObject = problemConverter.toDataObject(problem);
        if (dataObject.getId() == null) {
            algorithmProblemMapper.insert(dataObject);
            problem.setId(dataObject.getId());
            problem.setCreatedAt(dataObject.getCreatedAt());
            problem.setUpdatedAt(dataObject.getUpdatedAt());
        } else {
            algorithmProblemMapper.updateById(dataObject);
        }
    }

    @Override
    public Optional<AlgorithmProblem> findById(Long id) {
        return Optional.ofNullable(problemConverter.toEntity(algorithmProblemMapper.selectById(id)));
    }

    @Override
    public Optional<AlgorithmProblem> findByIdForUpdate(Long id) {
        return Optional.ofNullable(problemConverter.toEntity(algorithmProblemMapper.selectByIdForUpdate(id)));
    }

    @Override
    public Page<AlgorithmProblem> findBankProblems(String keyword, String judgeStatus, Pageable pageable) {
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<AlgorithmProblemDO> page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(
                pageable.getPageNumber() + 1, pageable.getPageSize());
        IPage<AlgorithmProblemDO> result = algorithmProblemMapper.selectBankProblems(page, keyword, judgeStatus);
        List<AlgorithmProblem> content = result.getRecords().stream().map(problemConverter::toEntity).toList();
        return new PageImpl<>(content, pageable, result.getTotal());
    }

    @Override
    public List<AssessmentQuestion> findReferences(Long problemId) {
        return algorithmProblemMapper.selectReferences(problemId).stream().map(questionConverter::toEntity).toList();
    }

    @Override
    public long countReferences(Long problemId) {
        return algorithmProblemMapper.countReferences(problemId);
    }

    @Override
    public boolean existsById(Long id) {
        return algorithmProblemMapper.selectById(id) != null;
    }

    @Override
    public void deleteById(Long id) {
        algorithmProblemMapper.deleteById(id);
    }
}
