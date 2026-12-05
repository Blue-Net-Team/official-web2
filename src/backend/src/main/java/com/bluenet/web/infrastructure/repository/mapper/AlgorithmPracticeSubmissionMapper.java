package com.bluenet.web.infrastructure.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmPracticeSubmissionDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AlgorithmPracticeSubmissionMapper extends BaseMapper<AlgorithmPracticeSubmissionDO> {
    IPage<AlgorithmPracticeSubmissionDO> selectUserProblemHistory(
            IPage<AlgorithmPracticeSubmissionDO> page, @Param("userId") Long userId,
            @Param("problemId") Long problemId);

    AlgorithmPracticeSubmissionDO selectLatestByLanguage(
            @Param("userId") Long userId, @Param("problemId") Long problemId,
            @Param("language") String language);

    void deleteByProblemId(@Param("problemId") Long problemId);
}
