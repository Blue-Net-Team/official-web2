package com.bluenet.web.infrastructure.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmJudgeJobDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AlgorithmJudgeJobMapper extends BaseMapper<AlgorithmJudgeJobDO> {
    boolean existsActivePracticeByProblemId(@Param("problemId") Long problemId);

    List<Long> findPracticeIdsByProblemId(@Param("problemId") Long problemId);

    AlgorithmJudgeJobDO findByPracticeSubmissionId(@Param("practiceSubmissionId") Long practiceSubmissionId);

    void deletePracticeByProblemId(@Param("problemId") Long problemId);

    long countActiveByUserIdAndScene(@Param("userId") Long userId, @Param("scene") String scene);
}
