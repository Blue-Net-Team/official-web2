package com.bluenet.web.infrastructure.repository.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.vo.question_content.QuestionContent;
import com.bluenet.web.infrastructure.repository.handler.QuestionContentTypeHandler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName(value = "tb_algorithm_problem", autoResultMap = true)
public class AlgorithmProblemDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    @TableField(typeHandler = QuestionContentTypeHandler.class)
    private QuestionContent content;
    private AlgorithmProblemScope scope;
    private Long sourceProblemId;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
