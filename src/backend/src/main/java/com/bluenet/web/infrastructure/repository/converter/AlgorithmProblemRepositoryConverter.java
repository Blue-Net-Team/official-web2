package com.bluenet.web.infrastructure.repository.converter;

import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmProblemDO;
import org.springframework.stereotype.Component;

@Component
public class AlgorithmProblemRepositoryConverter {
    public AlgorithmProblemDO toDataObject(AlgorithmProblem entity) {
        if (entity == null) {
            return null;
        }
        return AlgorithmProblemDO.builder()
                .id(entity.getId())
                .title(entity.getTitle())
                .content(entity.getContent())
                .scope(entity.getScope())
                .sourceProblemId(entity.getSourceProblemId())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public AlgorithmProblem toEntity(AlgorithmProblemDO dataObject) {
        if (dataObject == null) {
            return null;
        }
        if (!(dataObject.getContent()instanceof AlgorithmContent content)) {
            throw new BadRequest("算法题库题目的内容类型无效，ID: " + dataObject.getId());
        }
        return AlgorithmProblem.reconstruct(
                dataObject.getId(),
                dataObject.getTitle(),
                content,
                dataObject.getScope(),
                dataObject.getSourceProblemId(),
                dataObject.getCreatedBy(),
                dataObject.getCreatedAt(),
                dataObject.getUpdatedAt());
    }
}
