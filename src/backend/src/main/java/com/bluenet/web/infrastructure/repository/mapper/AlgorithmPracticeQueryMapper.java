package com.bluenet.web.infrastructure.repository.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmPracticeProblemDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AlgorithmPracticeQueryMapper {
    /** SQL 性能投影：单条查询完成 READY 过滤、语言聚合和当前用户进度，避免应用层 N+1。 */
    IPage<AlgorithmPracticeProblemDO> selectPracticeProblems(
            IPage<AlgorithmPracticeProblemDO> page, @Param("userId") Long userId,
            @Param("keyword") String keyword, @Param("language") String language);
}
