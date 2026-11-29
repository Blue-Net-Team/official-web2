package com.bluenet.web.infrastructure.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmProblemDO;
import com.bluenet.web.infrastructure.repository.dataobject.AssessmentQuestionDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AlgorithmProblemMapper extends BaseMapper<AlgorithmProblemDO> {
    AlgorithmProblemDO selectByIdForUpdate(@Param("id") Long id);

    IPage<AlgorithmProblemDO> selectBankProblems(
            IPage<AlgorithmProblemDO> page,
            @Param("keyword") String keyword,
            @Param("judgeStatus") String judgeStatus);

    List<AssessmentQuestionDO> selectReferences(@Param("problemId") Long problemId);

    long countReferences(@Param("problemId") Long problemId);
}
